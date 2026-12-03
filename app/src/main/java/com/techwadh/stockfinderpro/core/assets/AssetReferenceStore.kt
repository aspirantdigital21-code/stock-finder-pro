package com.techwadh.stockfinderpro.core.assets

import android.content.Context

/** Isolated versioned metadata store. All calls from UI use Dispatchers.IO. */
internal class AssetReferenceStore(context:Context){
    private val prefs=context.applicationContext.getSharedPreferences("asset_references_v1",Context.MODE_PRIVATE)
    fun read():List<AssetReference> = synchronized(LOCK){readLocked()}
    private fun readLocked():List<AssetReference>{
        val raw=prefs.getString("references",null)?:return emptyList()
        return try{AssetReferencePolicy.decode(raw)}catch(_:Exception){error("Saved references unreadable; existing data preserved.")}
    }
    fun save(item:AssetReference)=synchronized(LOCK){
        val next=AssetReferencePolicy.upsert(readLocked(),item,System.currentTimeMillis())
        write(next)
    }
    fun remove(key:String)=synchronized(LOCK){write(readLocked().filterNot{it.key==key})}
    private fun write(items:List<AssetReference>){
        check(prefs.edit().putString("references",AssetReferencePolicy.encode(items)).commit()){"Could not save references"}
    }
    private companion object{val LOCK=Any()}
}
