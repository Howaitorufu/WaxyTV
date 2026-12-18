package fr.waxy.data

import fr.waxy.domain.*

/** The caller owns the database transaction covering read, edit and write. */
class PlaybackRepository(
 private val lookup:(String,String)->Mark?,
 private val save:(Mark)->Unit
){
 fun change(item:Entry,edit:(Mark)->Mark){
  val old=lookup(item.profile,item.id) ?: Mark(item.profile,item.id)
  val next=edit(old)
  require(next.profile==item.profile && next.id==item.id)
  save(next)
 }
}
