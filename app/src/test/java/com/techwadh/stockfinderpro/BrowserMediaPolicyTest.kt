package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.urlsearch.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class BrowserMediaPolicyTest{
    private val origin=requireNotNull(UrlVideoPolicy.url("https://media.example.org/watch"))
    private fun encoded(page:String,path:String)=JSONObject.quote(JSONObject().put("page",page).put("manifest",path).toString())
    @Test fun topLevelSameOriginOnly(){
        assertNotNull(BrowserMediaPolicy.navigation(origin,"https://media.example.org/another"))
        for(url in listOf("https://other.example.org/","http://media.example.org/","file:///x","https://media.example.org/watch?token=x","https://127.0.0.1/"))
            assertNull(BrowserMediaPolicy.navigation(origin,url))
    }
    @Test fun explicitRuntimeDeclarationBoundToPage(){
        val page=origin.toString()
        assertEquals("/media.json",BrowserMediaPolicy.declaration(origin,page,encoded(page,"/media.json"))?.manifestPath)
        assertNull(BrowserMediaPolicy.declaration(origin,page,encoded("https://media.example.org/another","/media.json")))
        for(path in listOf("//other.example.org/a.json","/a.json?token=x","/hidden.mp4","https://other.example.org/a.json"))
            assertNull(BrowserMediaPolicy.declaration(origin,page,encoded(page,path)))
        assertNull(BrowserMediaPolicy.declaration(origin,page,"null"))
        assertNull(BrowserMediaPolicy.declaration(origin,page,"a".repeat(4097)))
    }
}
