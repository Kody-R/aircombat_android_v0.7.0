package com.aircombat.nativeapp

import android.app.Application
import android.net.Uri
import android.util.AtomicFile
import androidx.lifecycle.AndroidViewModel
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import aircombat.*
import java.io.File

class CareerViewModel(private val context: Application): AndroidViewModel(context) {
    private fun asset(n:String)=context.assets.open("data/$n.json").bufferedReader().use { it.readText() }
    val catalog=Catalog(asset("cards"),asset("missions"),asset("simulation_rules"))
    val service=CareerService(catalog)
    val economy=Economy(service)
    private val storage=AtomicFile(File(context.filesDir,"career-native.json"))
    private val previous=AtomicFile(File(context.filesDir,"career-before-import.json"))
    var career by mutableStateOf<Career?>(null); private set
    var notice by mutableStateOf<String?>(null); private set
    var debrief by mutableStateOf<Debrief?>(null); private set
    var preview by mutableStateOf<Deployment?>(null); private set
    init { runCatching { val c=if(storage.baseFile.exists() || File(storage.baseFile.path+".bak").exists()) Career.decode(storage.readFully().decodeToString()) else Career.starter(asset("starter_career"));service.validate(c);save(c);career=c }.onFailure { notice="Career could not be opened: ${it.message}. Import a valid backup; existing data has not been reset." } }
    private fun write(file:AtomicFile,text:String) { val out=file.startWrite();try { out.write(text.encodeToByteArray());file.finishWrite(out) } catch(t:Throwable) { file.failWrite(out);throw t } }
    private fun save(c:Career)=write(storage,c.encode())
    fun clearNotice(){notice=null}
    private fun execute(action:()->Unit) { try { action() } catch(e:Exception) { notice=e.message ?: "Operation failed" } }
    fun update(transform:(Career)->Career)=execute { val c=career ?: error("Career unavailable");val next=transform(c);save(next);career=next;preview=null }
    fun select(id:Int)=update {service.select(it,id)}
    fun add(id:String,aircraft:Int)=update {service.loadout(it,it.slots(catalog.plane(aircraft))+id,aircraft)}
    fun remove(index:Int,aircraft:Int)=update { c->service.loadout(c,c.slots(catalog.plane(aircraft)).filterIndexed {i,_->i!=index},aircraft) }
    fun repair(aircraft:Int)=update {service.repair(it,aircraft)}
    fun addWingman(id:Int)=update {service.roster(it,it.wingmen+id)}
    fun removeWingman(id:Int)=update {service.roster(it,it.wingmen-id)}
    fun clearWingmen()=update {service.roster(it,emptyList())}
    fun formation(name:String)=update {service.roster(it,it.wingmen,name)}
    fun savePreset(key:String)=update {service.savePreset(it,key)}
    fun loadPreset(key:String)=update {service.loadPreset(it,key)}
    fun deletePreset(key:String)=update {service.deletePreset(it,key)}
    fun buy(id:String)=update { economy.buy(it,id) }
    fun recycle(id:String)=update { economy.recycle(it,id) }
    fun emergencyRecovery()=update(economy::emergencyRecovery)
    fun openPack()=execute {
        val c=career ?: error("Career unavailable")
        val result=economy.openPack(c)
        save(result.career);career=result.career;preview=null
    }
    fun setPilot(id:Int)=update {service.crew(it,id,it.support,it.maneuvers)}
    fun setSupport(id:Int)=update {service.crew(it,it.pilot,id,it.maneuvers)}
    fun toggleManeuver(id:Int)=update {service.crew(it,it.pilot,it.support,if(id in it.maneuvers) it.maneuvers-id else it.maneuvers+id)}
    fun prepare(enemy:Int?=null)=execute {preview=service.prepare(career ?: error("Career unavailable"),enemy)}
    fun setDifficulty(value:Int)=update {service.setDifficulty(it,value)}
    fun prepareCampaign(index:Int)=execute {preview=service.prepareCampaign(career ?: error("Career unavailable"),index)}
    fun clearPreview(){preview=null}
    fun simulate()=execute {
        val c=career ?: error("Career unavailable");val d=preview ?: error("Preview required"); require(c.revision==d.revision) {"Loadout changed; create a new preview"}
        val result=service.engine.resolve(d.preview,d.decks);val next=service.apply(c,d,result)
        if(!d.mission.duel){save(next);career=next}
        preview=null;debrief=Debrief(d.id,d.mission.name,result.passes,result.rank,d.decks.map { deck -> AircraftReport(catalog.plane(deck.id).name,deck.hull,if(d.mission.duel)deck.damage else result.damage.getValue(deck.id)) },d.formation,next.credits-c.credits,next.scrap-c.scrap,d.mission.duel,campaignMessage=campaignMessage(next.lastResult?.takeUnless { d.mission.duel }))
    }
    fun showLast()=execute {
        val r=career?.lastResult ?: error("No completed sortie")
        val ids=if(r.containsKey("squadron"))r.a("squadron").map {it.int()} else listOf(r.i("aircraft"))
        val reports=ids.map { id->val p=catalog.plane(id);AircraftReport(p.name,p.hull,if(r.containsKey("aircraft_damage"))r.o("aircraft_damage").i(id.toString()) else r.i("damage")) }
        debrief=Debrief(r.s("id"),r.s("name"),r.a("passes").map {it as Boolean},r.s("rank"),reports,r.s("formation","Balanced"),r.i("credits"),r.i("scrap"),false,true,campaignMessage(r))
    }
    private fun campaignMessage(r:Obj?):String? {
        val index=r?.get("campaign_index")?.int() ?: return null
        if(r["first_clear"]!=true)return if(r.a("passes").count {it==true}>=3) "Campaign replay completed · no first-clear reward" else "Campaign mission unsuccessful · retry available"
        val unlock=if(index==49) "Campaign complete!" else "Mission ${index+2} unlocked"
        val reward=r["reward_aircraft"]?.int()?.let { id -> if(r["duplicate_reward"]==true) "${catalog.plane(id).name} already owned · +10 scrap (included above)" else "Aircraft acquired: ${catalog.plane(id).name}" }
        return listOfNotNull("First clear",unlock,reward).joinToString(" · ")
    }
    fun closeDebrief(){debrief=null}
    fun export(uri:Uri)=execute {val c=career ?: error("Career unavailable");context.contentResolver.openOutputStream(uri,"wt")?.use {it.write(c.encode().encodeToByteArray())} ?: error("Cannot open destination");notice="Career backup exported"}
    fun restore(uri:Uri)=execute {
        val bytes=context.contentResolver.openInputStream(uri)?.use { input-> val out=java.io.ByteArrayOutputStream();val buf=ByteArray(8192);while(true){val n=input.read(buf);if(n<0)break;require(out.size()+n<=2_000_000){"Backup exceeds 2 MB"};out.write(buf,0,n)};out.toByteArray() } ?: error("Cannot read backup")
        val candidate=Career.decode(bytes.decodeToString());service.validate(candidate)
        if(storage.baseFile.exists() || File(storage.baseFile.path+".bak").exists()) write(previous,storage.readFully().decodeToString())
        save(candidate);career=candidate;preview=null;debrief=null;notice="Career restored. Previous career retained internally."
    }
}
data class AircraftReport(val name:String,val hull:Int,val damage:Int)
data class Debrief(val id:String,val name:String,val passes:List<Boolean>,val rank:String,val aircraft:List<AircraftReport>,val formation:String,val credits:Int,val scrap:Int,val duel:Boolean,val replay:Boolean=false,val campaignMessage:String?=null)
