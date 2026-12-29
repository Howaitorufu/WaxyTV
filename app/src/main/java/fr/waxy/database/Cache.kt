package fr.waxy.database

import androidx.room.*
import fr.waxy.domain.*
import kotlinx.coroutines.flow.Flow

@Database(entities=[Profile::class,Entry::class,Show::class,Mark::class],version=4,exportSchema=false)
abstract class Cache:RoomDatabase(){abstract fun dao():Library}

private const val cards="""SELECT e.*, coalesce(m.favorite,0) favorite,coalesce(m.position,0) position,
 coalesce(m.duration,0) duration,coalesce(m.seen,0) seen FROM Entry e
 LEFT JOIN Mark m ON m.profile=e.profile AND m.id=e.id WHERE e.profile=:p """
private const val recent="""SELECT e.*, m.favorite, m.position, m.duration, m.seen,
 m.time AS watched, coalesce(s.title,'') AS seriesTitle
 FROM Mark m JOIN Entry e ON e.profile=m.profile AND e.id=m.id
 LEFT JOIN Entry s ON s.profile=e.profile AND s.id=e.parent AND s.kind='Séries'
 WHERE m.profile=:p AND m.time>0 AND e.kind=:kind
 AND (:adult OR (e.adult=0 AND coalesce(s.adult,0)=0))
 AND (:kind!='Épisodes' OR s.id IS NOT NULL)
 AND (:parent='' OR e.parent=:parent) """
@Dao
interface Library {
 @Query("SELECT DISTINCT categoryId,category AS name FROM Entry WHERE profile=:p AND kind=:kind AND parent='' AND category!=''")
 fun categoryRefs(p:String,kind:String):Flow<List<CategoryRef>>

 @Query(cards+" AND e.kind=:kind AND e.parent=:parent AND ((e.categoryId IN (:ids)) OR (e.categoryId='' AND e.category IN (:names))) AND (:search='' OR instr(lower(e.title),lower(:search))>0) AND (:fav=0 OR m.favorite=1) AND (:newest=0 OR e.added>0) ORDER BY CASE WHEN :newest THEN e.added END DESC,e.number,e.title,e.id LIMIT 81 OFFSET :offset")
 fun kidsBrowse(p:String,kind:String,parent:String,ids:List<String>,names:List<String>,search:String,fav:Boolean,newest:Boolean,offset:Int):Flow<List<Card>>

 @Query(cards+" AND e.kind IN (:kinds) AND e.parent='' AND ((e.categoryId IN (:ids)) OR (e.categoryId='' AND e.category IN (:names))) AND ((:mode!='continue' OR (m.position>0 AND m.time>0)) AND (:mode!='recent' OR m.time>0) AND (:mode!='fav' OR m.favorite=1) AND (:mode!='added' OR e.added>0)) ORDER BY CASE WHEN :mode IN ('recent','continue') THEN m.time END DESC,CASE WHEN :mode='added' THEN e.added END DESC,e.number,e.id LIMIT 24")
 fun kidsShelf(p:String,kinds:List<String>,ids:List<String>,names:List<String>,mode:String):Flow<List<Card>>

 @Query(cards+" AND e.kind IN (:kinds) AND e.parent='' AND ((e.categoryId IN (:ids)) OR (e.categoryId='' AND e.category IN (:names))) AND (:history=0 OR m.time>0) AND (:fav=0 OR m.favorite=1) ORDER BY CASE WHEN :history THEN m.time END DESC,e.kind,e.number,e.title LIMIT 81 OFFSET :offset")
 fun kidsPage(p:String,kinds:List<String>,ids:List<String>,names:List<String>,history:Boolean,fav:Boolean,offset:Int):Flow<List<Card>>

 @Query("SELECT id FROM Entry WHERE profile=:p AND kind='Direct' AND (:category='' OR category=:category) AND (:adult OR adult=0) ORDER BY number,title,id")
 fun channelIds(p:String,category:String,adult:Boolean):List<String>

 @Query("UPDATE Entry SET profile=:p WHERE profile=:stage") fun publishEntries(stage:String,p:String)
 @Query("UPDATE Show SET profile=:p WHERE profile=:stage") fun publishShows(stage:String,p:String)
 @Query("UPDATE Profile SET guideUpdated=:now WHERE id=:p") fun guideDate(p:String,now:Long)
 @Query("DELETE FROM Entry WHERE profile=:p AND parent=:parent") fun clearEpisodes(p:String,parent:String)
 @Query("DELETE FROM Entry WHERE profile=:p AND parent!='' AND NOT EXISTS (SELECT 1 FROM Entry s WHERE s.profile=:p AND s.id=Entry.parent AND s.kind='Séries')") fun prune(p:String)

 // SQLite returns the row carrying the single MAX per series. Break time ties by rowid.
 @Query(recent+""" AND (:grouped=0 OR m.rowid IN (
 SELECT m2.rowid FROM Entry e2 JOIN Mark m2 ON m2.profile=e2.profile AND m2.id=e2.id
 WHERE e2.profile=:p AND e2.kind=:kind AND m2.time>0
 AND (:adult OR e2.adult=0) GROUP BY e2.parent
 HAVING MAX(printf('%020d:%020d',m2.time,m2.rowid)) IS NOT NULL))
 ORDER BY m.time DESC,m.rowid DESC LIMIT 20""")
 fun recentItems(p:String,kind:String,parent:String,grouped:Boolean,adult:Boolean):Flow<List<Recent>>

 @Query(cards+""" AND e.parent=:parent AND e.kind='Épisodes' AND e.number>:number
 AND (:adult OR e.adult=0) ORDER BY e.number,e.id LIMIT 1""")
 fun following(p:String,parent:String,number:Int,adult:Boolean):Flow<Card?>

 @Query(cards+""" AND e.parent=:parent AND e.kind='Épisodes' AND e.number<:number
 AND (:adult OR e.adult=0) ORDER BY e.number DESC,e.id DESC LIMIT 1""")
 fun preceding(p:String,parent:String,number:Int,adult:Boolean):Flow<Card?>
 @Query(cards+" AND (:adult OR e.adult=0) AND e.id=:id")
 fun watch(p:String,id:String,adult:Boolean):Flow<Card?>
 @Query(cards+""" AND (:adult OR e.adult=0) AND e.kind IN (:kinds)
 AND (:mode!='continue' OR (m.position>0 AND m.time>0))
 AND (:mode!='recent' OR m.time>0)
 AND (:mode!='fav' OR m.favorite=1)
 AND (:mode!='added' OR e.added>0)
 AND (:mode!='rating' OR e.rating>0)
 AND (:mode!='archive' OR e.archive>0)
 ORDER BY CASE WHEN :mode IN ('recent','continue') THEN m.time END DESC,
 CASE WHEN :mode='added' THEN e.added END DESC,
 CASE WHEN :mode='rating' THEN e.rating END DESC,e.number,e.id LIMIT 18""")
 fun shelf(p:String,kinds:List<String>,mode:String,adult:Boolean):Flow<List<Card>>
 @Query(cards+""" AND (:adult OR e.adult=0) AND e.kind=:kind AND e.parent=:parent
 AND (:category='' OR e.category=:category) AND (:search='' OR instr(lower(e.title),lower(:search))>0)
 AND (:fav=0 OR m.favorite=1) AND (:newest=0 OR e.added>0)
 AND (:archive=0 OR e.archive>0)
 ORDER BY CASE WHEN :newest THEN e.added END DESC,e.number,e.title,e.id LIMIT 81 OFFSET :offset""")
 fun browse(p:String,kind:String,category:String,parent:String,adult:Boolean,search:String,fav:Boolean,newest:Boolean,archive:Boolean,offset:Int):Flow<List<Card>>
 @Query("SELECT * FROM Show WHERE profile=:p AND channel=:channel AND start>=:since AND end<=:now ORDER BY start DESC LIMIT 200")
 fun past(p:String,channel:String,since:Long,now:Long):Flow<List<Show>>

 @Query("SELECT * FROM Profile ORDER BY name") fun profiles():Flow<List<Profile>>
 @Insert(onConflict=OnConflictStrategy.REPLACE) fun save(profile:Profile)
 @Insert(onConflict=OnConflictStrategy.REPLACE) fun entries(items:List<Entry>)
 @Insert(onConflict=OnConflictStrategy.REPLACE) fun shows(items:List<Show>)
 @Insert(onConflict=OnConflictStrategy.REPLACE) fun save(mark:Mark)
 @Query("SELECT * FROM Mark WHERE profile=:p AND id=:id") fun mark(p:String,id:String):Mark?
 @Query("DELETE FROM Entry WHERE profile=:p AND (:all OR parent='')") fun clear(p:String,all:Boolean)
 @Query("DELETE FROM Mark WHERE profile=:p") fun forget(p:String)
 @Query("DELETE FROM Profile WHERE id=:p") fun remove(p:String)
 @Query("DELETE FROM Show WHERE profile=:p") fun clearGuide(p:String)
 @Query("SELECT DISTINCT category FROM Entry WHERE profile=:p AND kind=:kind AND (:adult OR adult=0) AND parent=:parent ORDER BY category")
 fun groups(p:String,kind:String,adult:Boolean,parent:String):Flow<List<String>>
 @Query(cards+""" AND (:adult OR e.adult=0) AND (:kind='' OR e.kind=:kind)
 AND (:category='' OR e.category=:category) AND (:parent='' OR e.parent=:parent)
 AND (:history OR e.parent=:parent) AND (:fav=0 OR m.favorite=1) AND (:history=0 OR m.time>0)
 AND (:search='' OR instr(lower(e.title),lower(:search))>0)
 ORDER BY CASE WHEN :history THEN m.time END DESC,e.kind,e.number,e.title LIMIT 80 OFFSET :offset""")
 fun page(p:String,kind:String,category:String,parent:String,adult:Boolean,fav:Boolean,history:Boolean,search:String,offset:Int):Flow<List<Card>>
 @Query(cards+" AND (:adult OR e.adult=0) AND e.kind=:kind AND e.parent=:parent AND m.time>0 ORDER BY m.time DESC LIMIT 1")
 fun last(p:String,kind:String,parent:String,adult:Boolean):Card?
 @Query("SELECT * FROM Show WHERE profile=:p AND channel IN (:channels) AND start<:until AND end>:from ORDER BY start")
 fun guide(p:String,channels:List<String>,from:Long,until:Long):Flow<List<Show>>
 @Query("SELECT * FROM Show WHERE profile=:p AND channel IN (:channels) AND start<=:now AND end>:now ORDER BY start")
 fun currentGuide(p:String,channels:List<String>,now:Long):Flow<List<Show>>
 @Query("SELECT * FROM Entry WHERE profile=:p AND id=:id") fun entry(p:String,id:String):Flow<Entry?>
}
val upgrade=object:androidx.room.migration.Migration(1,2){
 override fun migrate(db:androidx.sqlite.db.SupportSQLiteDatabase){
  db.execSQL("ALTER TABLE Entry ADD COLUMN added INTEGER NOT NULL DEFAULT 0")
  db.execSQL("ALTER TABLE Entry ADD COLUMN rating REAL NOT NULL DEFAULT 0")
  db.execSQL("ALTER TABLE Entry ADD COLUMN archive INTEGER NOT NULL DEFAULT 0")
  db.execSQL("ALTER TABLE Entry ADD COLUMN backdrop TEXT NOT NULL DEFAULT ''")
 }
}

val guideMigration=object:androidx.room.migration.Migration(2,3){
 override fun migrate(db:androidx.sqlite.db.SupportSQLiteDatabase){
  db.execSQL("ALTER TABLE Profile ADD COLUMN guideUpdated INTEGER NOT NULL DEFAULT 0")
 }
}

val kidsCategoryMigration=object:androidx.room.migration.Migration(3,4){
 override fun migrate(db:androidx.sqlite.db.SupportSQLiteDatabase){
  db.execSQL("ALTER TABLE Entry ADD COLUMN categoryId TEXT NOT NULL DEFAULT ''")
  db.execSQL("CREATE INDEX IF NOT EXISTS index_Entry_profile_kind_categoryId ON Entry(profile,kind,categoryId)")
 }
}
