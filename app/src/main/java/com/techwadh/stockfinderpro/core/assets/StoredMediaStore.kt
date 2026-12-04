package com.techwadh.stockfinderpro.core.assets

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.UUID

/** Isolated private store. Atomic directory publication keeps metadata and bytes together.
 *  Call on IO; only normalized, decoded local JPEGs from the image importer may be inserted.
 */
internal class StoredMediaStore(private val root:File){
    private fun dir(f:File)=Files.isDirectory(f.toPath(),LinkOption.NOFOLLOW_LINKS)
    private fun regular(f:File)=Files.isRegularFile(f.toPath(),LinkOption.NOFOLLOW_LINKS)
    private fun ensureRoot(){
        if(!Files.exists(root.toPath(),LinkOption.NOFOLLOW_LINKS))check(root.mkdirs())
        check(dir(root)){"Media storage unavailable"}
    }
    private fun children():List<File>{
        ensureRoot()
        return requireNotNull(root.listFiles()).toList()
    }
    private fun folder(id:String):File{
        require(StoredMediaCodec.uuid(id))
        return File(root,id)
    }
    private fun media(folder:File)=File(folder,"media.jpg")
    private fun metadata(folder:File)=File(folder,"record.json")
    private fun read(folder:File):StoredMedia{
        check(dir(folder))
        val f=metadata(folder)
        check(regular(f)&&f.length() in 1..StoredMediaCodec.MAX_METADATA)
        return StoredMediaCodec.decode(f.readText(Charsets.UTF_8)).also{check(it.id==folder.name)}
    }
    data class Snapshot(val items:List<StoredMedia>,val unreadable:Int,val retainedBytes:Long)
    fun snapshot():Snapshot=synchronized(LOCK){
        val entries=children()
        var unreadable=0
        val items=entries.filter{StoredMediaCodec.uuid(it.name)}.mapNotNull{
            runCatching{read(it)}.getOrElse{unreadable++;null}
        }.sortedByDescending{it.createdAt}
        Snapshot(items,unreadable,physicalBytes(entries))
    }
    // Include abandoned staging/tombstones in quota; never traverse or remove unrelated descendants.
    private fun physicalBytes(entries:List<File>):Long=entries.filter{dir(it)}.sumOf{d->
        listOf(media(d),metadata(d)).filter{regular(it)}.sumOf{it.length()}
    }
    private fun hex(digest:MessageDigest)=digest.digest().joinToString(""){"%02x".format(it.toInt() and 255)}
    fun insertNormalized(source:File,title:String,width:Int,height:Int,credit:String,
        origin:CommonsImageOrigin?=null,checkActive:()->Unit={}):StoredMedia=synchronized(LOCK){
        require(regular(source)&& (origin==null||CommonsImagePolicy.valid(origin)))
        val bytes=source.length()
        require(bytes in 1..StoredMediaCodec.MAX_ITEM_BYTES&&width in 1..2048&&height in 1..2048)
        val entries=children()
        check(entries.count{StoredMediaCodec.uuid(it.name)}<StoredMediaCodec.MAX_ITEMS){"Media library full"}
        check(physicalBytes(entries)+bytes+StoredMediaCodec.MAX_METADATA<=StoredMediaCodec.MAX_TOTAL_BYTES){"Media storage limit reached"}
        check(root.usableSpace>=StoredMediaCodec.RESERVE+bytes+StoredMediaCodec.MAX_METADATA){"Not enough storage"}
        val id=UUID.randomUUID().toString()
        val staging=File(root,"stage_"+id)
        check(staging.mkdir())
        var published=false
        try{
            val digest=MessageDigest.getInstance("SHA-256")
            var copied=0L
            source.inputStream().use{input->
                // Normalized JPEG signature; the Android importer performs the actual raster decode.
                val first=input.read();val second=input.read();val third=input.read()
                require(first==255&&second==216&&third==255){"Expected normalized JPEG"}
                val prefix=byteArrayOf(first.toByte(),second.toByte(),third.toByte())
                FileOutputStream(media(staging)).use{out->
                    out.write(prefix);digest.update(prefix);copied=3
                    val buffer=ByteArray(64*1024)
                    while(true){
                        checkActive();val n=input.read(buffer);if(n<0)break
                        if(n==0)continue
                        copied+=n
                        check(copied<=bytes&&root.usableSpace>=StoredMediaCodec.RESERVE+n){"Copy limit exceeded"}
                        out.write(buffer,0,n);digest.update(buffer,0,n)
                    }
                    check(copied==bytes){"Incomplete copy"}
                    out.fd.sync()
                }
            }
            val record=StoredMedia(id,StoredMediaCodec.cleanText(title,100).ifBlank{"Local image"},
                MediaKind.IMAGE,"image/jpeg",copied,hex(digest),width,height,System.currentTimeMillis(),
                StoredMediaCodec.cleanText(credit,500),origin)
            val json=StoredMediaCodec.encode(record).toByteArray(Charsets.UTF_8)
            check(json.size<=StoredMediaCodec.MAX_METADATA)
            FileOutputStream(metadata(staging)).use{it.write(json);it.fd.sync()}
            checkActive()
            Files.move(staging.toPath(),folder(id).toPath(),StandardCopyOption.ATOMIC_MOVE)
            published=true
            record
        }finally{if(!published)cleanKnown(staging)}
    }
    /** Full byte-for-byte digest verification. No cached marker or path from metadata. */
    fun verify(id:String,checkActive:()->Unit={}):Boolean=synchronized(LOCK){
        checkActive();ensureRoot()
        val f=folder(id)
        val record=runCatching{read(f)}.getOrNull()?:return@synchronized false
        val blob=media(f)
        if(!regular(blob)||blob.length()!=record.bytes)return@synchronized false
        val digest=MessageDigest.getInstance("SHA-256")
        var count=0L
        blob.inputStream().use{input->
            val b=ByteArray(64*1024)
            while(true){checkActive();val n=input.read(b);if(n<0)break;if(n==0)continue
                count+=n;if(count>record.bytes)return@synchronized false;digest.update(b,0,n)}
        }
        checkActive()
        count==record.bytes&&hex(digest)==record.sha256
    }
    /** Resolve only a verified immutable asset matching the saved identity and digest. */
    fun verifiedImage(id:String,sha256:String,checkActive:()->Unit={}):Pair<StoredMedia,File>?=synchronized(LOCK){
        ensureRoot()
        val f=folder(id)
        val record=runCatching{read(f)}.getOrNull()?:return@synchronized null
        if(record.sha256!=sha256||!verify(id,checkActive))return@synchronized null
        record to media(f)
    }
    /** Caller must serialize project ownership checks with project writes. */
    fun remove(id:String,isReferenced:()->Boolean={false}):Boolean=synchronized(LOCK){
        if(isReferenced())return@synchronized false
        ensureRoot()
        val f=folder(id)
        if(!dir(f))return@synchronized false
        // Do not delete an unknown or malformed directory.
        read(f)
        val tomb=File(root,"removed_"+UUID.randomUUID())
        Files.move(f.toPath(),tomb.toPath(),StandardCopyOption.ATOMIC_MOVE)
        cleanKnown(tomb)
        true
    }
    private fun cleanKnown(f:File){
        if(!dir(f))return
        // Only our two fixed regular files. Unknown files or links remain for manual investigation.
        listOf(media(f),metadata(f)).forEach{if(regular(it))it.delete()}
        f.delete()
    }
    companion object{private val LOCK=Any()}
}
