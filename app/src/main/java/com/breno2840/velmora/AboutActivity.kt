package com.breno2840.velmora

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.breno2840.velmora.ui.ExpressiveAboutScreen
import com.breno2840.velmora.ui.ExpressiveLicenseInfo
import com.breno2840.velmora.ui.VelmoraExpressiveTheme
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.breno2840.velmora.ui.VelmoraUi

class AboutActivity : ComponentActivity() {
    private val bg get() = VelmoraUi.Background
    private val surface get() = VelmoraUi.Surface
    private val accent get() = VelmoraUi.Primary
    private val mainText get() = VelmoraUi.Text
    private val muted get() = VelmoraUi.Muted
    private data class LicenseEntry(val name:String,val version:String,val license:String,val asset:String,val detail:String)
    private var selectedLicenseTitle by mutableStateOf<String?>(null)
    private var selectedLicenseText by mutableStateOf<String?>(null)
    private val entries=listOf(
        LicenseEntry("Material Components for Android","1.13.0","Apache License 2.0","licenses/irurueta-android-gl-curl.txt","Componentes visuais e elementos de interface."),
        LicenseEntry("AndroidX Core","1.15.0","Apache License 2.0","licenses/irurueta-android-gl-curl.txt","Compatibilidade e integração com recursos Android."),
        LicenseEntry("Irurueta Android GL Utils","1.0.9","Apache License 2.0","licenses/irurueta-android-gl-curl.txt","Utilitários OpenGL usados pelo leitor."),
        LicenseEntry("Irurueta Android GL Curl","código incorporado","Apache License 2.0","licenses/irurueta-android-gl-curl.txt","Motor de dobra de página incorporado e ajustado para o Velmora."),
        LicenseEntry("Junrar","8.1.2","UnRAR License","licenses/unrar-license.txt","Leitura e extração de arquivos RAR."),
        LicenseEntry("SLF4J API","2.0.17","MIT License","licenses/mit-slf4j.txt","Dependência de logging utilizada pelo Junrar.")
    )

    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        VelmoraUi.configure(this)
        WindowCompat.setDecorFitsSystemWindows(window,true)
        window.statusBarColor=bg
        window.navigationBarColor=bg
        setContent {
            VelmoraExpressiveTheme {
                ExpressiveAboutScreen(
                    version = BuildConfig.VERSION_NAME,
                    licenses = entries.map { ExpressiveLicenseInfo(it.name, it.version, it.license, it.asset, it.detail) },
                    selectedLicenseTitle = selectedLicenseTitle,
                    selectedLicenseText = selectedLicenseText,
                    onOpenLicense = ::openLicense,
                    onCloseLicense = { selectedLicenseTitle = null; selectedLicenseText = null },
                    onBack = { finish() }
                )
            }
        }
    }
    private fun openLicense(title: String, asset: String) {
        selectedLicenseTitle = title
        selectedLicenseText = runCatching { assets.open(asset).bufferedReader().use { it.readText() } }
            .getOrElse { "Não foi possível abrir o texto desta licença." }
    }
    private fun screen():View{
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(bg)}
        val bar=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(18),dp(10),dp(18),dp(10))}
        bar.addView(text("‹",30,mainText,true).apply{gravity=Gravity.CENTER;contentDescription="Voltar";setOnClickListener{finish()}},LinearLayout.LayoutParams(dp(42),dp(42)))
        bar.addView(text("Sobre o Velmora",18,mainText,true).apply{setPadding(dp(10),0,0,0)})
        root.addView(bar)
        val scroll=ScrollView(this).apply{clipToPadding=false}
        val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(22),dp(18),dp(22),dp(30))}
        val hero=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;setPadding(dp(20),dp(27),dp(20),dp(26));background=rounded(surface,dp(22))}
        hero.addView(text("V",48,accent,true).apply{gravity=Gravity.CENTER;typeface=Typeface.create("serif",Typeface.BOLD)})
        hero.addView(text("VELMORA",18,mainText,true).apply{gravity=Gravity.CENTER;letterSpacing=.18f;setPadding(0,dp(8),0,0)})
        hero.addView(text("Biblioteca e leitor digital offline",12,muted,false).apply{gravity=Gravity.CENTER;setPadding(0,dp(6),0,0)})
        hero.addView(text("Versão ${BuildConfig.VERSION_NAME}",11,accent,true).apply{gravity=Gravity.CENTER;setPadding(0,dp(13),0,0)})
        body.addView(hero)
        body.addView(section("CRÉDITOS"),LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(27);bottomMargin=dp(10)})
        listOf("Desenvolvimento" to "Breno2840","Plataforma" to "Android nativo · Kotlin","Projeto" to "Biblioteca local, leitura e organização offline").forEach{body.addView(row(it.first,it.second))}
        body.addView(section("LICENÇA DO VELMORA"),LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(27);bottomMargin=dp(10)})
        body.addView(row("Velmora · Todos os direitos reservados","Copyright © 2026 Breno2840 · Licença proprietária").apply {
            isClickable=true
            isFocusable=true
            setOnClickListener { showOwnLicense() }
        })
        body.addView(section("BIBLIOTECAS DE TERCEIROS"),LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(27);bottomMargin=dp(10)})
        entries.forEach{entry->body.addView(row(entry.name,"${entry.version} · ${entry.license}\n${entry.detail}").apply{isClickable=true;isFocusable=true;setOnClickListener{showLicense(entry)}})}
        body.addView(text("Toque em um componente para consultar o texto integral da licença.",11,muted,false).apply{setPadding(2,dp(12),2,0)})
        scroll.addView(body)
        root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        ViewCompat.setOnApplyWindowInsetsListener(root){view,insets->val bars=insets.getInsets(WindowInsetsCompat.Type.systemBars());view.setPadding(0,bars.top,0,bars.bottom);insets}
        ViewCompat.requestApplyInsets(root)
        return root
    }
    private fun showOwnLicense(){
        val value=runCatching{assets.open("licenses/velmora-proprietary.txt").bufferedReader().use{it.readText()}}
            .getOrElse{"Não foi possível abrir o texto desta licença."}
        val content=TextView(this).apply{text=value;textSize=12f;setTextColor(mainText);typeface=Typeface.create("sans-serif",Typeface.NORMAL);setLineSpacing(dp(3).toFloat(),1f);setPadding(dp(18),dp(16),dp(18),dp(16));setTextIsSelectable(true)}
         showLicenseDialog("Velmora · Licença proprietária", content)
    }
    private fun showLicense(entry:LicenseEntry){
        val value=runCatching{assets.open(entry.asset).bufferedReader().use{it.readText()}}.getOrElse{"Não foi possível abrir o texto desta licença."}
        val content=TextView(this).apply{text=value;textSize=11f;setTextColor(mainText);typeface=Typeface.MONOSPACE;setPadding(dp(18),dp(14),dp(18),dp(14));setTextIsSelectable(true)}
         showLicenseDialog("${entry.name} · ${entry.license}", content)
    }
    private fun showLicenseDialog(title: String, content: TextView) {
        val scroll = ScrollView(this).apply {
            addView(content)
            setBackgroundColor(surface)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle(title)
            .setView(scroll)
            .setPositiveButton("Fechar", null)
            .create()
        dialog.show()
        dialog.window?.setBackgroundDrawable(rounded(surface, dp(20)))
        dialog.window?.setLayout(
            minOf(resources.displayMetrics.widthPixels - dp(36), dp(520)),
            minOf(resources.displayMetrics.heightPixels - dp(140), dp(620))
        )
    }
    private fun row(title:String,detail:String)=LinearLayout(this).apply{
        orientation=LinearLayout.VERTICAL;setPadding(dp(15),dp(13),dp(15),dp(13));background=rounded(surface,dp(14))
        addView(text(title,14,mainText,true));addView(text(detail,11,muted,false).apply{setPadding(0,dp(5),0,0)})
    }.also{it.layoutParams=LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(7)}}
    private fun section(value:String)=text(value,10,accent,true).apply{letterSpacing=.14f}
    private fun text(value:String,size:Int,color:Int,bold:Boolean)=TextView(this).apply{text=value;textSize=size.toFloat();setTextColor(color);typeface=Typeface.create("sans-serif",if(bold)Typeface.BOLD else Typeface.NORMAL);includeFontPadding=false}
    private fun rounded(color:Int,radius:Int)=GradientDrawable().apply{setColor(color);cornerRadius=radius.toFloat()}
    private fun dp(value:Int)=(value*resources.displayMetrics.density).toInt()
}
