package com.techwadh.stockfinderpro.feature.urlsearch

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.http.SslError
import android.view.ViewGroup
import android.webkit.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.techwadh.stockfinderpro.feature.studio.StudioPanel
import okhttp3.HttpUrl

/** Official inline page playback; no native JS bridge, session export or source ad filtering. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun SourceBrowserPanel(page:HttpUrl,onClose:()->Unit,onHandoff:(BrowserMediaDeclaration)->Unit){
    val context=LocalContext.current
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val handoff by rememberUpdatedState(onHandoff)
    var address by remember(page){mutableStateOf(page.toString())}
    var status by remember(page){mutableStateOf("")}
    var loading by remember(page){mutableStateOf(true)}
    var committed by remember(page){mutableStateOf<String?>(null)}
    var canBack by remember(page){mutableStateOf(false)}
    var declaration by remember(page){mutableStateOf<BrowserMediaDeclaration?>(null)}
    var dead by remember(page){mutableStateOf(false)}
    var privacy by remember(page){mutableStateOf(false)}
    val filter=remember(page){java.util.concurrent.atomic.AtomicBoolean(false)}
    val blocked=remember(page){java.util.concurrent.atomic.AtomicInteger(0)}
    var blockedCount by remember(page){mutableIntStateOf(0)}
    LaunchedEffect(page){while(true){kotlinx.coroutines.delay(500);blockedCount=blocked.get()}}
    val view=remember(page){
        WebView(context).apply{
            settings.apply{
                javaScriptEnabled=true
                domStorageEnabled=true
                allowFileAccess=false
                allowContentAccess=false
                mixedContentMode=WebSettings.MIXED_CONTENT_NEVER_ALLOW
                javaScriptCanOpenWindowsAutomatically=false
                setSupportMultipleWindows(true)
                mediaPlaybackRequiresUserGesture=true
                safeBrowsingEnabled=true
            }
            CookieManager.getInstance().setAcceptThirdPartyCookies(this,false)
            webChromeClient=object:WebChromeClient(){
                override fun onCreateWindow(view:WebView?,isDialog:Boolean,isUserGesture:Boolean,resultMsg:android.os.Message?)=false
                override fun onPermissionRequest(request:PermissionRequest){request.deny()}
                override fun onGeolocationPermissionsShowPrompt(origin:String?,callback:GeolocationPermissions.Callback?){callback?.invoke(origin,false,false)}
                override fun onShowFileChooser(webView:WebView?,filePathCallback:ValueCallback<Array<android.net.Uri>>?,fileChooserParams:FileChooserParams?):Boolean{
                    filePathCallback?.onReceiveValue(null);return true
                }
            }
            webViewClient=object:WebViewClient(){
                override fun shouldInterceptRequest(view:WebView,request:WebResourceRequest):WebResourceResponse?{
                    if(filter.get()&&request.method=="GET"&&BrowserPrivacyPolicy.block(page.host,request.url.host,request.isForMainFrame)){
                        blocked.incrementAndGet()
                        return WebResourceResponse("text/plain","UTF-8",java.io.ByteArrayInputStream(byteArrayOf()))
                    }
                    return null
                }
                override fun shouldOverrideUrlLoading(view:WebView,request:WebResourceRequest):Boolean{
                    if(!request.isForMainFrame)return request.url.scheme !in listOf("https","about","blob","data")
                    val allowed=BrowserMediaPolicy.navigation(page,request.url.toString())!=null
                    if(!allowed)status="Navigation outside the eligible source origin blocked."
                    return !allowed
                }
                override fun onPageStarted(view:WebView,url:String,favicon:Bitmap?){
                    committed=null;declaration=null;loading=true
                    if(BrowserMediaPolicy.navigation(page,url)==null){
                        view.stopLoading();loading=false;status="Unsupported navigation blocked."
                    }else{address=url;status=""}
                }
                override fun onPageFinished(view:WebView,url:String){
                    loading=false;canBack=view.canGoBack()
                    if(BrowserMediaPolicy.navigation(page,url)!=null&&view.url==url)address=url
                }
                override fun onPageCommitVisible(view:WebView,url:String){
                    committed=BrowserMediaPolicy.navigation(page,url)?.toString()
                }
                override fun onReceivedError(view:WebView,request:WebResourceRequest,error:WebResourceError){
                    if(request.isForMainFrame){committed=null;loading=false;status="Source page unavailable in the in-app browser."}
                }
                override fun onReceivedSslError(view:WebView,handler:SslErrorHandler,error:SslError){
                    handler.cancel();committed=null;loading=false;status="Secure connection rejected."
                }
                override fun onRenderProcessGone(view:WebView,detail:RenderProcessGoneDetail):Boolean{
                    dead=true;committed=null;loading=false;declaration=null
                    (view.parent as? ViewGroup)?.removeView(view)
                    view.destroy()
                    status="Browser renderer stopped. Close and reopen the source."
                    return true
                }
            }
            setDownloadListener{_,_,_,_,_->status="Use publisher media handoff for supported downloads."}
        }
    }
    DisposableEffect(view,lifecycle){
        val observer=LifecycleEventObserver{_,event->
            if(!dead)when(event){
                Lifecycle.Event.ON_RESUME->view.onResume()
                Lifecycle.Event.ON_PAUSE->view.onPause()
                else->Unit
            }
        }
        lifecycle.addObserver(observer)
        view.loadUrl(page.toString())
        onDispose{
            lifecycle.removeObserver(observer)
            if(!dead){
                view.stopLoading()
                view.onPause()
                (view.parent as? ViewGroup)?.removeView(view)
                view.destroy()
            }
        }
    }
    StudioPanel("Source browser","Close",onClose){
        Text(address,maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.labelMedium)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            OutlinedButton(enabled=!dead&&canBack,onClick={committed=null;view.goBack()},modifier=Modifier.weight(1f)){Text("Back")}
            OutlinedButton(enabled=!dead,onClick={committed=null;view.reload()},modifier=Modifier.weight(1f)){Text("Reload")}
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text("Analytics protection",style=MaterialTheme.typography.labelMedium)
                Text("Third-party cookies off · "+blockedCount+" analytics requests blocked",style=MaterialTheme.typography.labelSmall)
            }
            Switch(checked=privacy,onCheckedChange={privacy=it;filter.set(it);if(!dead){committed=null;view.reload()}},enabled=!dead)
        }
        if(loading)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(!dead)AndroidView(factory={view},modifier=Modifier.weight(1f).fillMaxWidth())
        else Spacer(Modifier.weight(1f))
        if(status.isNotBlank())Text(status,style=MaterialTheme.typography.bodySmall,maxLines=3,overflow=TextOverflow.Ellipsis)
        Button(enabled=!dead&&!loading&&committed!=null,onClick={
            val expected=committed
            if(expected==null||view.url!=expected){status="Wait for the source page to finish loading."}
            else{
                // Read only the publisher's explicit, dynamically inserted declaration.
                // Do not hook fetch/XHR, inspect video URLs, cookies, storage or network headers.
                view.evaluateJavascript("""(function(){const m=document.querySelectorAll('meta[name="stockfinder-media-manifest"]');if(m.length!==1)return null;const p=m[0].content;if(!p||p.length>1024||location.href.length>2048)return null;return JSON.stringify({page:location.href,manifest:p});})()"""){result->
                    if(!dead&&committed==expected&&view.url==expected){
                        declaration=BrowserMediaPolicy.declaration(page,expected,result)
                        status=if(declaration==null)"No supported publisher declaration found. Use the source player." else "Publisher media handoff available."
                    }
                }
            }
        },modifier=Modifier.fillMaxWidth()){Text("Check publisher media")}
        Text("Official player remains unchanged. Web content and its ads may appear; native tools require an explicit publisher declaration or eligible direct link.",style=MaterialTheme.typography.labelSmall)
    }
    declaration?.let{item->
        AlertDialog(onDismissRequest={declaration=null},title={Text("Publisher media handoff")},text={Text("Use this page's declared media list in Search? Native requests will not use browser cookies or session headers. Confirm access and editing rights in Search.")},
            confirmButton={TextButton(onClick={declaration=null;handoff(item)}){Text("Open media tools")}},
            dismissButton={TextButton(onClick={declaration=null}){Text("Stay here")}})
    }
}
