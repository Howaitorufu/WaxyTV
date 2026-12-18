package fr.waxy.epg

import fr.waxy.domain.Show
import java.io.InputStream
import java.util.*
import java.text.SimpleDateFormat
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.*
import org.xml.sax.helpers.DefaultHandler

private val format=object:ThreadLocal<SimpleDateFormat>(){
 override fun initialValue()=SimpleDateFormat("yyyyMMddHHmmssZ",Locale.US).apply {isLenient=false}
}
private val xmlDate=Regex("""([0-9]{14})\s*(Z|[+-](?:0[0-9]|1[0-7])(?::?[0-5][0-9])?|[+-]18(?::?00)?)?""")
internal fun stamp(value:String?):Long? {
 val (date,zone)=xmlDate.matchEntire(value?.trim() ?: return null)?.destructured ?: return null
 val offset=when(zone.length){
  0,1 -> "+0000"
  3 -> zone+"00"
  else -> zone.replace(":","")
 }
 return runCatching {format.get()!!.parse(date+offset)!!.time}.getOrNull()
}
fun xmltv(input:InputStream,profile:String,emit:(Show)->Unit) {
 val reader=SAXParserFactory.newInstance().newSAXParser().xmlReader
 runCatching {reader.setFeature("http://xml.org/sax/features/external-general-entities",false)}
 runCatching {reader.setFeature("http://xml.org/sax/features/external-parameter-entities",false)}
 reader.entityResolver=EntityResolver { _,_->InputSource("".reader()) }
 reader.contentHandler=object:DefaultHandler(){
  var show:Show?=null
  val text=StringBuilder()
  override fun startElement(uri:String?,name:String?,tag:String,a:Attributes) {
   text.clear()
   if(tag=="programme") {
    show=null
    val s=stamp(a.getValue("start")) ?: return
    val e=stamp(a.getValue("stop")) ?: return
    if(e>s) show=Show(profile,a.getValue("channel") ?: return,s,e,"","")
   }
  }
  override fun characters(c:CharArray,start:Int,length:Int){ if(text.length<16000) text.append(c,start,length) }
  override fun endElement(uri:String?,name:String?,tag:String){
   val current=show ?: return
   when(tag) {
    "title"->show=current.copy(title=text.toString().trim())
    "desc"->show=current.copy(details=text.toString().trim())
    "programme"->{ if(current.title.isNotBlank()) emit(current);show=null }
   }
  }
 }
 reader.parse(InputSource(input))
}


