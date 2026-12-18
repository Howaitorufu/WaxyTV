package fr.waxy.domain

internal fun Profile.revise(label:String,kind:String,previous:Access,next:Access,seal:(Access)->String):Profile {
 require(label.isNotBlank() && next.url.isNotBlank())
 return if(kind==type && previous==next) copy(name=label)
 else copy(name=label,type=kind,secret=seal(next),updated=0)
}
