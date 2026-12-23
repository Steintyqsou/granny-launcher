package hu.steintyqsou.grannylauncher.ui

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.HttpAuthHandler
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.setFragmentResultListener
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.AppLanguage
import hu.steintyqsou.grannylauncher.core.BridgeProtocol
import hu.steintyqsou.grannylauncher.core.Keyboard
import hu.steintyqsou.grannylauncher.core.LauncherSettings
import hu.steintyqsou.grannylauncher.databinding.FragmentBridgeWebBinding
import hu.steintyqsou.grannylauncher.radio.RadioHub
import hu.steintyqsou.grannylauncher.radio.RadioService

/**
 * A híd beállító weboldala, beépített megjelenítőben — mint egy router
 * beállítása. Az oldal maga a hídon fut (esp8266/rf_bridge/web.ino); itt csak:
 *
 * - automatikus belépés a telefon által tudott jelszóval (ha nem jó, megkérdezzük);
 * - a lap csak a hídon belül navigálhat (a védett mód alatt nincs böngésző);
 * - mentéskor az oldal szól (`Granny.pending` / `Granny.saved`), és a telefon
 *   megjegyzi az új jelszót, illetve otthoni hálózatnál a híd `.local` nevét.
 */
class BridgeWebFragment : Fragment() {

    private var _binding: FragmentBridgeWebBinding? = null
    private val binding get() = _binding!!

    private val viewModel: LauncherViewModel by activityViewModels()
    private val host get() = requireActivity() as MainActivity
    private val settings get() = viewModel.settings.value ?: LauncherSettings()

    private var authTries = 0
    private var boundToWifi = false

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentBridgeWebBinding.inflate(inflater, container, false)
        return binding.root
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        StatusBarBinder.bind(binding.statusBar, viewLifecycleOwner, requireContext())
        binding.title.screenTitle.text = getString(R.string.bridge_web_title)
        binding.back.root.onPress(host.pressMode) { host.goBack(Screen.SETTINGS_BRIDGE) }

        setFragmentResultListener(REQ_PASSWORD) { _, bundle ->
            val pass = bundle.getString(TextInputFragment.RESULT_TEXT).orEmpty()
            if (pass.isNotEmpty()) {
                host.preferences.bridgePassword = pass
                authTries = 0
                load()
            }
        }

        bindToWifi()
        binding.web.apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = false
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.setSupportZoom(true)
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            addJavascriptInterface(Bridge(), "Granny")
            webViewClient = Client()
        }
        load()
    }

    private val url: String
        get() = BridgeProtocol.webUrl(settings.radioAddress, host.preferences.appLanguage() == AppLanguage.EN)

    private fun load() {
        showMessage(getString(R.string.bridge_web_loading, url.removePrefix("http://").substringBefore('/')))
        binding.web.loadUrl(url)
    }

    private fun showMessage(text: String?) {
        val b = _binding ?: return
        b.message.text = text.orEmpty()
        b.message.visibility = if (text == null) View.GONE else View.VISIBLE
    }

    private inner class Client : WebViewClient() {

        override fun onPageFinished(view: WebView, url: String) {
            showMessage(null)
        }

        /** Csak a hídon belül: külső hivatkozás nem nyílik. */
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
            request.url.host != android.net.Uri.parse(url).host

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (!request.isForMainFrame) return
            showMessage(getString(R.string.bridge_web_unreachable))
        }

        override fun onReceivedHttpAuthRequest(view: WebView, handler: HttpAuthHandler, hostName: String, realm: String) {
            // Elsore a telefon altal tudott jelszo; ha az nem jo, megkerdezzuk.
            if (authTries++ == 0) {
                handler.proceed(BridgeProtocol.WEB_USER, host.preferences.bridgePassword)
                return
            }
            handler.cancel()
            showMessage(getString(R.string.bridge_web_wrong_password))
            host.showTextInput(
                requestKey = REQ_PASSWORD,
                title = getString(R.string.bridge_password_known),
                initial = "",
                layout = Keyboard.Layout.LETTERS,
                maxLength = 63,
                systemKeyboard = true,
            )
        }
    }

    /** Az oldal szól a mentésről. A JavaScript-szálon jön: a fő szálra tesszük. */
    private inner class Bridge {
        @Volatile private var pass = ""
        @Volatile private var name = ""
        @Volatile private var ssid = ""

        @JavascriptInterface
        fun pending(pass: String, name: String, ssid: String) {
            this.pass = pass
            this.name = name.trim().lowercase(java.util.Locale.ROOT)
            this.ssid = ssid.trim()
        }

        @JavascriptInterface
        fun saved() {
            val p = pass
            val n = name
            val s = ssid
            view?.post { onSaved(p, n, s) }
        }
    }

    private fun onSaved(pass: String, name: String, ssid: String) {
        if (!isAdded) return
        if (pass.isNotEmpty()) host.preferences.bridgePassword = pass
        RadioHub.setDefaults(false)
        // Otthoni halozatra kerult: onnantol a .local neve az allando cime.
        val hostName = name.ifEmpty { RadioHub.bridgeStatus?.host.orEmpty() }
        if (ssid.isNotEmpty() && hostName.isNotEmpty()) {
            viewModel.updateSettings { it.copy(radioAddress = "$hostName.local") }
        } else if (ssid.isEmpty()) {
            // Sajat halozat: a cime mindig ugyanaz.
            viewModel.updateSettings { it.copy(radioAddress = hu.steintyqsou.grannylauncher.radio.BridgeClient.AP_ADDRESS) }
        }
        RadioService.sync(requireContext())
    }

    /**
     * Internet nélküli Wi-Fi-n (a híd saját hálózata) az Android a mobilnetet
     * használná: a lap idejére a Wi-Fi-hez kötjük az alkalmazást.
     */
    private fun bindToWifi() {
        val cm = requireContext().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        @Suppress("DEPRECATION")
        val wifi = cm.allNetworks.firstOrNull { n ->
            cm.getNetworkCapabilities(n)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        } ?: return
        boundToWifi = runCatching { cm.bindProcessToNetwork(wifi) }.getOrDefault(false)
    }

    private fun unbind() {
        if (!boundToWifi) return
        val cm = context?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        runCatching { cm.bindProcessToNetwork(null) }
        boundToWifi = false
    }

    override fun onDestroyView() {
        unbind()
        _binding?.web?.apply {
            stopLoading()
            removeJavascriptInterface("Granny")
            destroy()
        }
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val REQ_PASSWORD = "bridge_web_password"
    }
}
