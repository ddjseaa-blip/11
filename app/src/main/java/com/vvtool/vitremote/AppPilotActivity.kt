package com.vvtool.vitremote

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.*
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat

class AppPilotActivity : ComponentActivity() {
    private lateinit var web: WebView
    private lateinit var progressBar: ProgressBar
    private lateinit var errorOverlay: View
    private lateinit var errorText: TextView
    private lateinit var outerLayout: LinearLayout
    private var loadTimedOut = false
    private var currentUrl = ""
    private var retryCount = 0
    private var adminUrl = ""
    
    private val handler = Handler(Looper.getMainLooper())
    
    /** ★★★ Reduced from 45s to 15s ★★★ */
    private val loadTimeout = Runnable {
        if (::web.isInitialized && web.progress < 100) {
            loadTimedOut = true
            progressBar.visibility = View.GONE
            showError("This website is taking too long to respond. Check the connection and tap to retry.")
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        adminUrl = intent.getStringExtra("url") ?: "https://www.google.com"
        
        // Build UI
        outerLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        
        // Progress bar
        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                6
            )
            max = 100
        }
        outerLayout.addView(progressBar)
        
        // Error text (shown on top when error occurs)
        errorText = TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            gravity = android.view.Gravity.CENTER
            text = "Error loading page. Tap to retry."
            setTextColor(0xFF888888.toInt())
            textSize = 16f
            setPadding(16, 32, 16, 32)
            setBackgroundColor(0xFFF5F5F5.toInt())
            visibility = View.GONE
            setOnClickListener { retryLoad() }
        }
        outerLayout.addView(errorText)
        errorOverlay = errorText
        
        // WebView
        web = WebView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
                1f
            )
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                loadWithOverviewMode = true
                useWideViewPort = true
                builtInZoomControls = true
                displayZoomControls = false
                setSupportZoom(true)
                allowFileAccess = false
                allowContentAccess = true
                if (Build.VERSION.SDK_INT >= 21) {
                    mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                }
                cacheMode = WebSettings.LOAD_DEFAULT
            }
            
            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    loadTimedOut = false
                    currentUrl = url ?: ""
                    progressBar.visibility = View.VISIBLE
                    progressBar.progress = 0
                    errorOverlay.visibility = View.GONE
                    handler.removeCallbacks(loadTimeout)
                    handler.postDelayed(loadTimeout, 15_000L)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    handler.removeCallbacks(loadTimeout)
                    progressBar.visibility = View.GONE
                    currentUrl = url ?: ""
                }

                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val url = request?.url?.toString() ?: return false
                    if (url.startsWith("http://") || url.startsWith("https://")) {
                        return false
                    }
                    try {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                        startActivity(intent)
                    } catch (e: Exception) {}
                    return true
                }

                override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
                    handler?.proceed()
                }

                override fun onReceivedHttpError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    errorResponse: WebResourceResponse?
                ) {
                    super.onReceivedHttpError(view, request, errorResponse)
                    val statusCode = errorResponse?.statusCode ?: return
                    if (statusCode == 503 && retryCount < 3) {
                        retryCount++
                        view?.reload()
                    }
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    super.onReceivedError(view, request, error)
                    val errorCode = error?.errorCode ?: return
                    if (errorCode == WebViewClient.ERROR_HOST_LOOKUP ||
                        errorCode == WebViewClient.ERROR_CONNECT ||
                        errorCode == WebViewClient.ERROR_TIMEOUT) {
                        showError("Could not load the website. Check your connection and tap to retry.")
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    progressBar.progress = newProgress
                    if (newProgress >= 100) {
                        handler.removeCallbacks(loadTimeout)
                        progressBar.visibility = View.GONE
                    }
                }

                override fun onPermissionRequest(request: PermissionRequest?) {
                    request?.grant(request.resources)
                }
            }
        }
        outerLayout.addView(web)
        
        setContentView(outerLayout)
        
        // Handle back
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (web.canGoBack()) {
                    web.goBack()
                } else {
                    finish()
                }
            }
        })
        
        // Load URL
        web.loadUrl(adminUrl)
    }

    private fun showError(message: String) {
        errorText.text = message
        errorOverlay.visibility = View.VISIBLE
        progressBar.visibility = View.GONE
    }

    private fun retryLoad() {
        retryCount = 0
        errorOverlay.visibility = View.GONE
        if (currentUrl.isNotBlank()) {
            web.loadUrl(currentUrl)
        } else if (adminUrl.isNotBlank()) {
            web.loadUrl(adminUrl)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        web.destroy()
        super.onDestroy()
    }
}


