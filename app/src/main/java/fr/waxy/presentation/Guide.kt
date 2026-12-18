package fr.waxy.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.waxy.domain.*
import java.text.SimpleDateFormat
import java.util.*

const val HALF=1800000L
fun time(ms:Long,format:String="HH:mm")=SimpleDateFormat(format,Locale.FRANCE).format(Date(ms))
@Composable fun Schedule(shows:List<Show>,now:Long){
 val s=shows.firstOrNull{now>=it.start && now<it.end}
 if(s!=null){
  Text(time(s.start)+"  "+s.title,maxLines=1)
  WaxyProgress((now-s.start).toFloat()/(s.end-s.start),Modifier.fillMaxWidth().padding(vertical=4.dp))
 }
 shows.firstOrNull { it.start>now }?.let {Text("Ensuite   "+time(it.start)+"  "+it.title,style=MaterialTheme.typography.bodySmall,maxLines=1)}
}
