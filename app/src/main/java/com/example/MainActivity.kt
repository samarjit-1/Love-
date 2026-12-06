package com.example

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
    )
    setContent {
      MyApplicationTheme {
        OurLoveStoryScreen()
      }
    }
  }
}

private class AndroidLoveBridge(private val context: Context) {
  @JavascriptInterface
  fun copyHtmlCode(): Boolean {
    return try {
      val htmlContent =
        context.assets.open("index.html").bufferedReader(Charsets.UTF_8).use { it.readText() }
      val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
      val clip = ClipData.newPlainText("Our Love Story index.html", htmlContent)
      clipboard.setPrimaryClip(clip)
      true
    } catch (_: Exception) {
      false
    }
  }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OurLoveStoryScreen() {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  var filePathCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 12)
    ) { uris ->
      val callback = filePathCallback
      filePathCallback = null
      if (uris.isNotEmpty()) {
        callback?.onReceiveValue(uris.toTypedArray())
      } else {
        callback?.onReceiveValue(null)
      }
    }

  BackHandler {
    val webView = webViewRef
    if (webView != null) {
      webView.evaluateJavascript("window.handleNativeBack && window.handleNativeBack()") { result ->
        if (result == "false" || result == "null") {
          (context as? Activity)?.finish()
        }
      }
    } else {
      (context as? Activity)?.finish()
    }
  }

  DisposableEffect(lifecycleOwner, webViewRef) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> webViewRef?.onResume()
        Lifecycle.Event.ON_PAUSE -> webViewRef?.onPause()
        Lifecycle.Event.ON_DESTROY -> {
          filePathCallback?.onReceiveValue(null)
          filePathCallback = null
          webViewRef?.destroy()
          webViewRef = null
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  val romanticBackdrop =
    Brush.linearGradient(
      colors = listOf(Color(0xFFFF2D6A), Color(0xFFE11D48), Color(0xFFC026D3), Color(0xFF6D28D9))
    )

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(romanticBackdrop)
        .windowInsetsPadding(WindowInsets.safeDrawing)
  ) {
    AndroidView(
      modifier = Modifier.fillMaxSize().testTag("love_story_webview"),
      factory = { ctx ->
        WebView(ctx).apply {
          setBackgroundColor(AndroidColor.TRANSPARENT)
          isVerticalScrollBarEnabled = false
          isHorizontalScrollBarEnabled = false

          settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = true
            allowContentAccess = true
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
            cacheMode = WebSettings.LOAD_DEFAULT
          }

          addJavascriptInterface(AndroidLoveBridge(ctx.applicationContext), "AndroidBridge")

          webViewClient = WebViewClient()

          webChromeClient =
            object : WebChromeClient() {
              override fun onShowFileChooser(
                webView: WebView?,
                callback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?,
              ): Boolean {
                filePathCallback?.onReceiveValue(null)
                filePathCallback = callback
                return try {
                  photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                  )
                  true
                } catch (_: Exception) {
                  filePathCallback = null
                  false
                }
              }
            }

          loadUrl("file:///android_asset/index.html")
          webViewRef = this
        }
      },
    )
  }
}
