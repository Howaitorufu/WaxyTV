package fr.waxy.presentation

import android.app.ActivityManager
import android.os.Build
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import fr.waxy.BuildConfig

@Composable fun Diagnostic(vm:Model,close:()->Unit){
 val context=LocalContext.current
 val clipboard=LocalClipboardManager.current
 val memory=remember{
  runCatching{
   val info=ActivityManager.MemoryInfo()
   (context.getSystemService(android.content.Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(info)
   "${info.availMem/1048576} Mio"
  }.getOrDefault("—")
 }
 val report=listOf("Waxy IPTV ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
  "${Build.MANUFACTURER} ${Build.MODEL}","Android ${Build.VERSION.RELEASE} · API ${Build.VERSION.SDK_INT}",
  "ABI · ${Build.SUPPORTED_ABIS.joinToString()}","Mémoire disponible · $memory",
  "Délai réseau · ${vm.options.timeout} s","Dernière session",vm.report.summary()).joinToString("\n")
 AlertDialog(onDismissRequest=close,title={Text("Diagnostic")},
  text={Text(report,Modifier.verticalScroll(rememberScrollState()))},
  confirmButton={WaxyButton("Fermer",click=close)},
  dismissButton={WaxyButton("Copier le diagnostic"){clipboard.setText(AnnotatedString(report))}})
}
