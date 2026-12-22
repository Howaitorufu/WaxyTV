package fr.waxy.domain

import androidx.room.*

@Entity
data class Profile(@PrimaryKey val id:String, val name:String,val type:String,val secret:String,val updated:Long=0,@ColumnInfo(defaultValue="0") val guideUpdated:Long=0)
data class Access(val url:String,val user:String="",val password:String="",val guide:String="")

@Entity(primaryKeys=["profile","id"], indices=[Index("profile","kind","category"),Index("profile","kind","categoryId"),Index("profile","parent"),Index("profile","title")])
data class Entry(val profile:String,val id:String,val title:String,val kind:String,
 val category:String="",val url:String="",val image:String="",val channel:String="",
 val info:String="",val parent:String="",val adult:Boolean=false,val number:Int=0,
 @ColumnInfo(defaultValue="0") val added:Long=0,
 @ColumnInfo(defaultValue="0") val rating:Double=0.0,
 @ColumnInfo(defaultValue="0") val archive:Int=0,
 @ColumnInfo(defaultValue="''") val backdrop:String="",
 @ColumnInfo(defaultValue="''") val categoryId:String="")

data class CategoryRef(val categoryId:String,val name:String)

@Entity(primaryKeys=["profile","channel","start"],indices=[Index("profile","start")])
data class Show(val profile:String,val channel:String,val start:Long,val end:Long,val title:String,val details:String)

@Entity(primaryKeys=["profile","id"],indices=[Index("profile","time")])
data class Mark(val profile:String,val id:String,val favorite:Boolean=false,val time:Long=0,
 val position:Long=0,val duration:Long=0,val seen:Boolean=false) {
 fun toggle()=copy(favorite=!favorite)
 fun played(now:Long,pos:Long,length:Long,finished:Boolean)=copy(time=now,
  position=if(finished) 0 else pos.coerceAtLeast(0),duration=length.coerceAtLeast(0),seen=seen||finished)
}
data class Card(@Embedded val item:Entry,val favorite:Boolean,val position:Long,val duration:Long,val seen:Boolean)
const val LIVE="Direct"
const val MOVIE="Films"
const val SERIES="Séries"
const val EP="Épisodes"
