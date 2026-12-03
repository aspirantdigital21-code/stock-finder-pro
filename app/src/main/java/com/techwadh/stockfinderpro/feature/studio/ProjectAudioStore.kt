package com.techwadh.stockfinderpro.feature.studio

import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardCopyOption
import java.util.UUID

internal enum class ProjectAudioTrack(val key:String){ VOICE("voice"), MUSIC("music") }

/** Private immutable blobs and atomic per-project reference index. No paths from imported JSON. */
internal class ProjectAudioStore(private val root:File){
    private val index=File(root,"index.json")
    private val blobs=File(root,"blobs")
    private fun uuid(s:String)=runCatching{UUID.fromString(s).toString()==s}.getOrDefault(false)
    private fun validateId(id:String){require(uuid(id)){"Invalid project or audio identity"}}
    private fun read():JSONObject {
        if(!index.exists())return JSONObject()
        require(index.length() in 1..1_048_576L){"Audio index unreadable"}
        val data=JSONObject(index.readText(Charsets.UTF_8))
        require(data.getInt("version")==1){"Unsupported audio index"}
        val projects=data.getJSONObject("projects")
        projects.keys().forEach{id->
            validateId(id)
            val tracks=projects.getJSONObject(id)
            tracks.keys().forEach{k->
                require(ProjectAudioTrack.entries.any{it.key==k})
                descriptor(tracks.getJSONObject(k))
            }
        }
        return projects
    }
    private data class Ref(val id:String,val name:String,val duration:Long,val recorded:Boolean,val bytes:Long)
    private fun descriptor(o:JSONObject):Ref{
        val id=o.getString("id");validateId(id)
        val n=o.getString("name");val d=o.getLong("duration");val b=o.getLong("bytes")
        require(n.length<=100&&NarrationPolicy.validDuration(d)&&b in 1..NarrationPolicy.MAX_BYTES){"Invalid audio reference"}
        return Ref(id,n,d,o.getBoolean("recorded"),b)
    }
    private fun Ref.json()=JSONObject().put("id",id).put("name",name).put("duration",duration).put("recorded",recorded).put("bytes",bytes)
    private fun blob(id:String):File {validateId(id);return File(blobs,id+".audio")}
    private fun ref(p:JSONObject,id:String,track:ProjectAudioTrack)=p.optJSONObject(id)?.optJSONObject(track.key)?.let(::descriptor)
    private fun references(p:JSONObject):Set<String> = buildSet{
        p.keys().forEach{id->val tracks=p.getJSONObject(id);tracks.keys().forEach{k->add(descriptor(tracks.getJSONObject(k)).id)}}
    }
    private fun ensureRoot(){
        check(root.isDirectory||root.mkdirs()){"Audio storage unavailable"}
        check(blobs.isDirectory||blobs.mkdirs()){"Audio storage unavailable"}
    }
    private fun write(p:JSONObject){
        ensureRoot()
        val bytes=JSONObject().put("version",1).put("projects",p).toString().toByteArray(Charsets.UTF_8)
        require(bytes.size<=1_048_576)
        val temp=File(root,"index_"+UUID.randomUUID()+".tmp")
        try{
            FileOutputStream(temp).use{it.write(bytes);it.fd.sync()}
            Files.move(temp.toPath(),index.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING)
        }finally{temp.delete()}
    }
    private fun prune(p:JSONObject,old:Set<String>){
        val live=references(p)
        (old-live).forEach{id->runCatching{blob(id).delete()}}
    }
    fun load(project:String,track:ProjectAudioTrack):NarrationAsset? = synchronized(LOCK){
        validateId(project)
        val r=ref(read(),project,track)?:return@synchronized null
        val file=blob(r.id)
        check(Files.isRegularFile(file.toPath(),LinkOption.NOFOLLOW_LINKS)&&file.length()==r.bytes){"Saved audio missing or damaged. Replace or remove it."}
        NarrationAsset(file,r.name,r.duration,r.recorded)
    }
    fun attach(project:String,track:ProjectAudioTrack,asset:NarrationAsset,checkActive:()->Unit={}):NarrationAsset = synchronized(LOCK){
        validateId(project);ensureRoot()
        val p=read();val old=references(p)
        val size=asset.file.length()
        require(NarrationPolicy.validDuration(asset.durationMs)&&NarrationPolicy.validCopy(size,root.usableSpace-size)){"Not enough storage for saved audio"}
        val id=UUID.randomUUID().toString();val destination=blob(id)
        val staging=File(blobs,id+".tmp")
        var committed=false
        try{
            var copied=0L
            asset.file.inputStream().use{input->FileOutputStream(staging).use{out->
                val buffer=ByteArray(64*1024)
                while(true){
                    checkActive();val n=input.read(buffer);if(n<0)break
                    copied+=n
                    check(copied<=size&&NarrationPolicy.validCopy(copied,root.usableSpace-n)){"Not enough storage for saved audio"}
                    out.write(buffer,0,n)
                }
                check(copied==size){"Audio copy incomplete"}
                out.fd.sync()
            }}
            checkActive()
            Files.move(staging.toPath(),destination.toPath(),StandardCopyOption.ATOMIC_MOVE)
            val r=Ref(id,asset.name.take(100),asset.durationMs,asset.recorded,size)
            val tracks=p.optJSONObject(project)?:JSONObject().also{p.put(project,it)}
            tracks.put(track.key,r.json())
            write(p);committed=true
            prune(p,old)
            NarrationAsset(destination,r.name,r.duration,r.recorded)
        }finally{
            staging.delete()
            if(!committed)destination.delete()
        }
    }
    fun remove(project:String,track:ProjectAudioTrack)=synchronized(LOCK){
        validateId(project);val p=read();val old=references(p)
        val tracks=p.optJSONObject(project)?:return@synchronized
        if(tracks.remove(track.key)==null)return@synchronized
        if(tracks.length()==0)p.remove(project)
        write(p);prune(p,old)
    }
    fun duplicate(from:String,to:String)=synchronized(LOCK){
        validateId(from);validateId(to);require(from!=to)
        val p=read();require(!p.has(to))
        val tracks=p.optJSONObject(from)?:return@synchronized
        p.put(to,JSONObject(tracks.toString()));write(p)
    }
    fun deleteProject(project:String)=synchronized(LOCK){
        validateId(project);val p=read();val old=references(p)
        if(p.remove(project)==null)return@synchronized
        write(p);prune(p,old)
    }
    fun bytes():Long=synchronized(LOCK){
        blobs.listFiles()?.filter{Files.isRegularFile(it.toPath(),LinkOption.NOFOLLOW_LINKS)}?.sumOf{it.length()}?:0L
    }
    companion object{private val LOCK=Any()}
}
