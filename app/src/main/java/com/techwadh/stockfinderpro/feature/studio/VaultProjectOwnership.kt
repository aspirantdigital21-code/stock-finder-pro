package com.techwadh.stockfinderpro.feature.studio

import android.content.Context

/** Same-process serialization of project writes and vault deletion. Unknown project metadata blocks deletion. */
internal object VaultProjectOwnership{
    val lock=Any()
    fun referenced(context:Context,id:String):Boolean{
        val prefs=context.applicationContext.getSharedPreferences("studio_project_v1",Context.MODE_PRIVATE)
        val projects=runCatching{
            prefs.all.filterKeys{it=="project"||it.startsWith("saved_")}.values.map{
                StudioCodec.decode(it as String)
            }
        }.getOrElse{return true}
        return StudioImagePolicy.references(projects,id)
    }
}
