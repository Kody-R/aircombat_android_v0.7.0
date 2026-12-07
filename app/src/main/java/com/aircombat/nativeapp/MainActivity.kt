package com.aircombat.nativeapp

import android.os.Bundle
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.Card as SurfaceCard
import aircombat.Card
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import aircombat.*
import kotlinx.coroutines.delay
import java.util.Locale

private val Navy=Color(0xFF0B1220);private val Panel=Color(0xFF14243A);private val Cyan=Color(0xFF38BDF8);private val Gold=Color(0xFFF59E0B);private val Green=Color(0xFF4ADE80);private val Violet=Color(0xFFA855F7);private val Muted=Color(0xFFA8B9CC)
private val palette=darkColorScheme(primary=Cyan,onPrimary=Navy,secondary=Violet,background=Navy,surface=Panel,surfaceVariant=Color(0xFF243850),onBackground=Color(0xFFF1F5F9),onSurface=Color(0xFFF1F5F9),onSurfaceVariant=Muted,error=Color(0xFFF87171))
private fun rarity(c:Card)=listOf(Color(0xFF94A3B8),Green,Color(0xFF60A5FA),Color(0xFFC4B5FD),Gold,Violet)[c.rarity]
private fun label(s:String)=s.replace('_',' ').replaceFirstChar {it.uppercase()}
private fun fmt(x:Double)=String.format(Locale.US,"%.1f",x)
private fun percent(x:Double)="${fmt(x*100)}%"
private fun roleArt(role:String)=when(role.lowercase()){ "agile"->R.drawable.role_agile;"armored"->R.drawable.role_armored;"heavy"->R.drawable.role_heavy;"interceptor"->R.drawable.role_interceptor;"stealth"->R.drawable.role_stealth;else->R.drawable.role_multirole }
class MainActivity:ComponentActivity(){override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent { MaterialTheme(colorScheme=palette){Surface(Modifier.fillMaxSize()){AirCombat()} } } }}
@Composable private fun AirCombat(vm:CareerViewModel=viewModel()) {
    var tab by rememberSaveable {mutableStateOf("Command")};var detail by rememberSaveable {mutableStateOf<String?>(null)};var compareA by rememberSaveable {mutableStateOf<Int?>(null)};var compareB by rememberSaveable {mutableStateOf<Int?>(null)}
    var importUri by remember {mutableStateOf<Uri?>(null)}
    val exporter=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){it?.let(vm::export)}
    val importer=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){importUri=it}
    importUri?.let { uri->AlertDialog(onDismissRequest={importUri=null},title={Text("Restore career?")},text={Text("This replaces your current career. A copy of the previous save will be retained internally.")},confirmButton={TextButton(onClick={importUri=null;vm.restore(uri)}){Text("Restore")}},dismissButton={TextButton(onClick={importUri=null}){Text("Cancel")}}) }
    vm.notice?.let {AlertDialog(onDismissRequest=vm::clearNotice,title={Text("Command notice")},text={Text(it)},confirmButton={TextButton(onClick=vm::clearNotice){Text("OK")}})}
    val career=vm.career
    if(career==null){Column(Modifier.fillMaxSize().padding(24.dp),verticalArrangement=Arrangement.Center){Text("Career unavailable",style=MaterialTheme.typography.headlineMedium);Text("Import a valid native backup to recover.");Button(onClick={importer.launch(arrayOf("application/json","text/plain"))}){Text("Import backup")}};return}
    val tabs=listOf("Command","Collection","Hangar","Missions","Market")
    val icons=listOf("⌂","▤","✈","◎","◇")
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide=maxWidth>maxHeight && maxWidth>=600.dp
        val content:@Composable ()->Unit = {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().background(Panel).padding(horizontal=16.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("AIRCOMBAT",color=Cyan,fontWeight=FontWeight.ExtraBold);Text("TACTICAL COMMAND · NATIVE 0.4.0",style=MaterialTheme.typography.labelSmall,color=Muted)};Text("${career.credits} CR",color=Gold,fontWeight=FontWeight.Bold);Spacer(Modifier.width(12.dp));Text("${career.scrap} SC",color=Muted);TextButton(onClick={tab="Settings";detail=null;compareA=null;vm.clearPreview();vm.closeDebrief()}){Text("⚙",style=MaterialTheme.typography.titleLarge)}}
                val debrief=vm.debrief;val deployment=vm.preview
                when {
                    debrief!=null->DebriefScreen(debrief,vm.catalog.rules.a("phases").map {it.str()},{vm.closeDebrief();tab="Command"})
                    deployment!=null->PreviewScreen(deployment,vm.catalog,vm::simulate,vm::clearPreview)
                    detail!=null->CardDetail(vm.catalog.card(detail!!),career,vm, {detail=null},{ id->compareA=id;compareB=null;detail=null;tab="Collection"})
                    tab=="Collection" && compareA!=null->CompareScreen(vm.catalog,career,compareA!!,compareB,{compareB=it},{compareA=null;compareB=null})
                    tab=="Command"->CommandScreen(career,vm,{tab="Hangar"},{tab="Missions"},{tab="Collection"},{tab="Market"})
                    tab=="Collection"->CollectionScreen(vm.catalog,career,{detail=it},{compareA=career.active;compareB=null})
                    tab=="Hangar"->HangarScreen(career,vm)
                    tab=="Missions"->MissionsScreen(career,vm)
                    tab=="Market"->MarketScreen(career,vm,{detail=it})
                    else->SettingsScreen({exporter.launch("aircombat-career.json")},{importer.launch(arrayOf("application/json","text/plain"))})
                }
            }
        }
        if(wide){Row(Modifier.fillMaxSize()){NavigationRail(containerColor=Panel){tabs.forEachIndexed {i,t->NavigationRailItem(selected=tab==t,onClick={tab=t;detail=null;compareA=null;vm.clearPreview();vm.closeDebrief()},icon={Text(icons[i],color=if(tab==t)Cyan else Muted)},label={Text(t)})}};Box(Modifier.weight(1f)){content()}}}
        else{Column(Modifier.fillMaxSize()){Box(Modifier.weight(1f)){content()};NavigationBar(containerColor=Panel){tabs.forEachIndexed {i,t->NavigationBarItem(selected=tab==t,onClick={tab=t;detail=null;compareA=null;vm.clearPreview();vm.closeDebrief()},icon={Text(icons[i],color=if(tab==t)Cyan else Muted)},label={Text(t,style=MaterialTheme.typography.labelSmall,maxLines=1)})}}}}
    }
}
@Composable private fun Section(title:String,sub:String=""){Text(title,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold);if(sub.isNotEmpty())Text(sub,color=Muted,style=MaterialTheme.typography.bodySmall)}
@Composable private fun ScrollScreen(content:@Composable ColumnScope.()->Unit){Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp),content=content)}
@Composable private fun Tile(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit){SurfaceCard(modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(12.dp)){Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=content)}}
@Composable private fun StatLine(name:String,value:Double,scale:Double=115.0){Row(verticalAlignment=Alignment.CenterVertically){Text(label(name),Modifier.weight(1f),style=MaterialTheme.typography.bodySmall);Text(fmt(value),color=Cyan,fontWeight=FontWeight.Bold)};LinearProgressIndicator(progress={ (value/scale).toFloat().coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth().height(5.dp),color=Cyan,trackColor=Color(0xFF334155))}
@Composable private fun AircraftArt(c:Card,modifier:Modifier=Modifier){Image(painterResource(roleArt(c.role)),contentDescription="${c.role} role illustration, not exact airframe",modifier=modifier.fillMaxWidth().height(112.dp),contentScale=ContentScale.Fit)}
@Composable private fun CommandScreen(c:Career,vm:CareerViewModel,hangar:()->Unit,missions:()->Unit,collection:()->Unit,market:()->Unit)=ScrollScreen {
    Section("Command Center","Offline career · operational dashboard")
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf("Credits" to c.credits,"Scrap" to c.scrap,"Victories" to c.wins).forEach { (name,v)->Tile(Modifier.weight(1f)){Text(name,color=Muted,style=MaterialTheme.typography.labelSmall);Text(v.toString(),color=if(name=="Credits")Gold else Cyan,style=MaterialTheme.typography.titleLarge)}}}
    val p=vm.catalog.plane(c.active)
    Tile {Text("SQUADRON LEADER · ${c.squadIds.size}/4 · ${c.formation}",color=Cyan,style=MaterialTheme.typography.labelSmall);AircraftArt(p);Text(p.name,style=MaterialTheme.typography.headlineSmall);Text("${p.rarityName} · ${p.role} · Mastery ${c.mastery(p.index)}/10",color=Muted);Text("Hull ${p.hull-c.damage(p.index)}/${p.hull}",color=if(c.damage(p.index)==0)Green else Gold);LinearProgressIndicator(progress={(p.hull-c.damage(p.index)).toFloat()/p.hull},modifier=Modifier.fillMaxWidth());Button(onClick=hangar,modifier=Modifier.fillMaxWidth()){Text("Manage squadron")}}
    Tile{Text("Operations",style=MaterialTheme.typography.titleLarge);Text("${c.sorties} career sorties · repeatable patrols and practice duels");Button(onClick=missions,modifier=Modifier.fillMaxWidth()){Text("Select mission")}}
    Tile{Text("Collection",style=MaterialTheme.typography.titleLarge);Text("${c.owned.size}/220 aircraft · ${c.inventory.count {it.value>0}+c.owned.size}/400 unique cards");OutlinedButton(onClick=collection,modifier=Modifier.fillMaxWidth()){Text("Browse catalog")}}
    Tile{Text("Market & supply packs",style=MaterialTheme.typography.titleLarge);Text("Expand your inventory with credits earned in missions.",color=Muted);Button(onClick=market,modifier=Modifier.fillMaxWidth()){Text("Visit market")}}
    c.lastResult?.let {r->Tile{Text("Last sortie · ${r.s("rank")} rank");Text(r.s("name"));Text("+${r.i("credits")} CR · +${r.i("scrap")} SC");OutlinedButton(onClick=vm::showLast){Text("Review debrief")}}}
}
private fun owned(c:Career,p:Card)=if(p.category=="planes")p.index in c.owned else (c.inventory[p.id]?:0)>0
@Composable private fun CollectionScreen(cat:Catalog,c:Career,open:(String)->Unit,compare:()->Unit){
    var q by rememberSaveable {mutableStateOf("")};var category by rememberSaveable {mutableStateOf("All")};var onlyOwned by rememberSaveable {mutableStateOf(false)}
    val filters=listOf("All","planes","weapons","equipment","pilots","support","maneuvers")
    val shown=remember(q,category,onlyOwned,c){cat.cards.filter{p->(category=="All"||p.category==category)&&(!onlyOwned||owned(c,p))&&("${p.name} ${p.id} ${p.role} ${p.collection} ${p.rarityName}".contains(q,true))}}
    Column(Modifier.fillMaxSize().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Section("Card collection","${shown.size} results · 400 original cards")
        OutlinedTextField(q,{q=it},label={Text("Search name, role, ID or rarity")},singleLine=true,modifier=Modifier.fillMaxWidth())
        LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){items(filters){f->FilterChip(selected=category==f,onClick={category=f},label={Text(label(f))})}}
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){FilterChip(selected=onlyOwned,onClick={onlyOwned=!onlyOwned},label={Text("Owned only")});Spacer(Modifier.weight(1f));TextButton(onClick=compare){Text("Compare aircraft")}}
        LazyVerticalGrid(columns=GridCells.Adaptive(148.dp),modifier=Modifier.weight(1f),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=12.dp)){items(shown,key={it.id}){p->
            SurfaceCard(Modifier.fillMaxWidth().border(1.dp,rarity(p),RoundedCornerShape(12.dp)).clickable{open(p.id)},colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(12.dp)){
                Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){Text(p.rarityName.uppercase(),color=rarity(p),style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold);if(p.category=="planes")AircraftArt(p) else Box(Modifier.fillMaxWidth().height(72.dp).background(Navy,RoundedCornerShape(8.dp)),contentAlignment=Alignment.Center){Text(when(p.category){"weapons"->"◎";"equipment"->"▣";"pilots"->"★";"support"->"◉";else->"↗"},style=MaterialTheme.typography.headlineLarge,color=Cyan)};Text(p.name,fontWeight=FontWeight.Bold,maxLines=2,overflow=TextOverflow.Ellipsis);Text(if(p.classified)"CLASSIFIED" else label(p.category),color=Muted,style=MaterialTheme.typography.labelSmall);if(p.category=="planes")Text("AC ${p.stats["air_combat"]?.toInt()} · AG ${p.stats["agility"]?.toInt()}",style=MaterialTheme.typography.labelSmall);Text(if(owned(c,p))"OWNED" else "UNOWNED",color=if(owned(c,p))Green else Muted,style=MaterialTheme.typography.labelSmall)}
            }
        }}
    }
}
@Composable private fun CardDetail(p:Card,c:Career,vm:CareerViewModel,back:()->Unit,compare:(Int)->Unit)=ScrollScreen {
    TextButton(onClick=back){Text("‹ Back")};Section(p.name,"${p.id} · ${p.rarityName}")
    Tile{Text(if(owned(c,p))"OWNED" else "UNOWNED",color=if(owned(c,p))Green else Muted);if(p.category=="planes"){AircraftArt(p);Text("${p.role} · ${p.collection}");Text("Hull ${p.hull} · Payload ${p.capacity} · ${p.slots} slots");if(p.classified){Text("CLASSIFIED PROJECT",color=Violet);Text(p.variant.s("project_id"));Text(p.variant.s("lore"));p.ability?.let {Text("${it.s("name")} · ${it.s("effect")} / ${it.i("power")}")};p.variant.o("research").forEach{(k,v)->Text("${label(k)}: $v",color=Muted)};Text("Research unlocks planned for a later release",color=Muted)};OutlinedButton(onClick={compare(p.index)},modifier=Modifier.fillMaxWidth()){Text("Compare aircraft")};if(p.index in c.owned)Button(onClick={vm.select(p.index);back()},modifier=Modifier.fillMaxWidth()){Text("Set active aircraft")}} else {Text(label(p.category));Text("Copies: ${c.inventory[p.id]?:0}");p.raw.filterKeys {it !in listOf("id","name","category","index","rarity","definition")}.forEach{(k,v)->Text("${label(k)}: $v")};p.definition.forEach{(k,v)->if(k!="name")Text("${label(k)}: $v")}}}
    if(p.category=="planes"){Tile{Text("Base ratings",fontWeight=FontWeight.Bold);p.stats.forEach{(k,v)->StatLine(k,v)}};Tile{Text("Compatible weapons (${p.compatible.size})");p.compatible.forEach{Text(vm.catalog.card(it).name,color=Muted,style=MaterialTheme.typography.bodySmall)}}}
}
@Composable private fun PlanePicker(cat:Catalog,title:String,selected:(Int)->Unit,back:()->Unit){var q by rememberSaveable {mutableStateOf("")};Column(Modifier.fillMaxSize().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){TextButton(onClick=back){Text("‹ Back")};Section(title);OutlinedTextField(q,{q=it},label={Text("Search 220 aircraft")},singleLine=true,modifier=Modifier.fillMaxWidth());LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)){items(cat.planes.filter{"${it.name} ${it.role} ${it.collection}".contains(q,true)},key={it.id}){p->Tile(Modifier.clickable{selected(p.index)}){Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(p.name,fontWeight=FontWeight.Bold);Text("${p.rarityName} · ${p.role}",color=rarity(p),style=MaterialTheme.typography.bodySmall)};Text("Select",color=Cyan)}}}}}}
@Composable private fun CompareScreen(cat:Catalog,c:Career,a:Int,b:Int?,pick:(Int)->Unit,back:()->Unit){
    var selecting by rememberSaveable(a,b){mutableStateOf(b==null)}
    if(selecting){PlanePicker(cat,"Compare with ${cat.plane(a).name}",{pick(it);selecting=false},{if(b==null)back() else selecting=false});return}
    val p=cat.plane(a);val other=cat.plane(b?:a)
    ScrollScreen{TextButton(onClick=back){Text("‹ Collection")};Section("Aircraft comparison","Original base ratings · no loadout bonuses")
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf(p,other).forEach{card->Tile(Modifier.weight(1f)){AircraftArt(card);Text(card.name,fontWeight=FontWeight.Bold);Text(card.rarityName,color=rarity(card));Text(if(owned(c,card))"Owned" else "Unowned",color=Muted);Text("Hull ${card.hull} · ${card.slots} slots",style=MaterialTheme.typography.bodySmall);Text("Payload ${card.capacity}",style=MaterialTheme.typography.bodySmall)}}}
        OutlinedButton(onClick={selecting=true},modifier=Modifier.fillMaxWidth()){Text("Change comparison aircraft")}
        Tile{cat.attributes.forEach{k->val x=p.stats.getValue(k);val y=other.stats.getValue(k);Text(label(k),color=Muted);Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){Column(Modifier.weight(1f)){Text(fmt(x),color=if(x>y)Green else Cyan);LinearProgressIndicator(progress={(x/115).toFloat()},modifier=Modifier.fillMaxWidth())};Column(Modifier.weight(1f)){Text(fmt(y),color=if(y>x)Green else Cyan);LinearProgressIndicator(progress={(y/115).toFloat()},modifier=Modifier.fillMaxWidth(),color=Violet)}}}}
    }
}
@Composable private fun HangarScreen(c:Career,vm:CareerViewModel){
    var editing by rememberSaveable {mutableStateOf<Int?>(null)}
    var pendingPreset by rememberSaveable {mutableStateOf<String?>(null)}
    val editId=editing?.takeIf {it in c.owned}
    pendingPreset?.let { key->AlertDialog(onDismissRequest={pendingPreset=null},title={Text("Replace preset $key?")},text={Text("Save the current wingmen, formation and crew over this slot?")},confirmButton={TextButton(onClick={vm.savePreset(key);pendingPreset=null}){Text("Save")}},dismissButton={TextButton(onClick={pendingPreset=null}){Text("Cancel")}}) }
    if(editId!=null){AircraftEditor(c,vm,editId){editing=null};return}
    ScrollScreen {
        Section("Squadron Command","Leader + three wingmen · ${c.squadIds.size}/4 deployed")
        val issue=vm.service.deploymentIssue(c)
        Tile {Text(if(issue==null)"READY FOR DEPLOYMENT" else "DEPLOYMENT BLOCKED",color=if(issue==null)Green else Gold,fontWeight=FontWeight.Bold);Text(issue?:"All selected aircraft and shared inventory are valid.",color=Muted);if(vm.economy.canRecover(c)){Text("All aircraft grounded and no repair affordable.",color=Gold);OutlinedButton(onClick=vm::emergencyRecovery){Text("Recover leader to 1 hull")}}}
        Tile {Text("Formation",style=MaterialTheme.typography.titleLarge)
            val bonuses=listOf("No bonus","+4 air combat","+4 survivability","+4 endurance")
            CareerService.FORMATIONS.forEachIndexed {i,name->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(selected=c.formation==name,onClick={vm.formation(name)});Column(Modifier.weight(1f).clickable{vm.formation(name)}){Text(name,fontWeight=FontWeight.Bold);Text(bonuses[i],color=Muted,style=MaterialTheme.typography.bodySmall)}}}
        }
        c.squadIds.forEachIndexed {i,id->val p=vm.catalog.plane(id)
            Tile {Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(if(i==0)"LEADER" else "WINGMAN $i",color=Cyan,style=MaterialTheme.typography.labelMedium);Text(p.name,style=MaterialTheme.typography.titleLarge);Text("Hull ${p.hull-c.damage(id)}/${p.hull} · Mastery ${c.mastery(id)}/10",color=Muted)};Box(Modifier.width(95.dp)){AircraftArt(p)}}
                if(c.damage(id)>=p.hull)Text("GROUNDED",color=MaterialTheme.colorScheme.error)
                Text("${c.slots(p).size}/${p.slots} cards · ${c.slots(p).sumOf{vm.catalog.card(it).weight}}/${p.capacity} payload",color=Muted)
                Button(onClick={editing=id},modifier=Modifier.fillMaxWidth()){Text("Edit loadout / repair")}
                if(i>0)Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(onClick={vm.select(id)},modifier=Modifier.weight(1f)){Text("Make leader")};OutlinedButton(onClick={vm.removeWingman(id)},modifier=Modifier.weight(1f)){Text("Remove")}}
            }
        }
        Tile {Text("Reserve aircraft",style=MaterialTheme.typography.titleLarge)
            val reserve=c.owned.filter{it !in c.squadIds}
            if(reserve.isEmpty())Text("Acquire more aircraft in the Market.",color=Muted)
            reserve.forEach {id->val p=vm.catalog.plane(id);Text(p.name,fontWeight=FontWeight.Bold);Text("Hull ${p.hull-c.damage(id)}/${p.hull}",color=Muted);Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){OutlinedButton(onClick={editing=id},modifier=Modifier.weight(1f)){Text("Edit")};OutlinedButton(onClick={vm.select(id)},modifier=Modifier.weight(1f)){Text("Lead")};Button(onClick={vm.addWingman(id)},enabled=c.wingmen.size<3,modifier=Modifier.weight(1f)){Text("Add")}}}
            if(c.wingmen.isNotEmpty())OutlinedButton(onClick=vm::clearWingmen,modifier=Modifier.fillMaxWidth()){Text("Remove all wingmen")}
        }
        Tile {Text("Shared inventory",style=MaterialTheme.typography.titleLarge);val used=vm.service.usage(c);if(used.isEmpty())Text("No equipment assigned",color=Muted);used.forEach{(id,n)->val have=c.inventory[id]?:0;Row{Text(vm.catalog.card(id).name,Modifier.weight(1f));Text("$n / $have",color=if(n>have)Gold else Green)}};Text("Cards on reserve aircraft are not counted until they deploy.",color=Muted,style=MaterialTheme.typography.bodySmall)}
        Tile {Text("Leader crew",style=MaterialTheme.typography.titleLarge);Text("Pilot, support and maneuvers affect the leader only.",color=Muted);CrewPicker("Pilot",c.pilot,vm.catalog.cards.filter{it.category=="pilots"&&owned(c,it)},vm::setPilot);if(c.pilot>=0)Text("Pilot level ${minOf(5,c.pilotWins(c.pilot)/3)}/5",color=Muted);CrewPicker("Support",c.support,vm.catalog.cards.filter{it.category=="support"&&owned(c,it)},vm::setSupport);Text("Maneuvers (${c.maneuvers.size}/3)",color=Cyan);vm.catalog.cards.filter{it.category=="maneuvers"&&owned(c,it)}.forEach{card->Row(verticalAlignment=Alignment.CenterVertically){Checkbox(checked=card.index in c.maneuvers,onCheckedChange={vm.toggleManeuver(card.index)},enabled=card.index in c.maneuvers||c.maneuvers.size<3);Column{Text(card.name);Text("${card.definition.s("effect")} · passive",color=Muted,style=MaterialTheme.typography.labelSmall)}}}}
        Tile {Text("Squadron presets",style=MaterialTheme.typography.titleLarge);Text("A/B/C store wingmen, formation and crew, not leader or equipment snapshots.",color=Muted);CareerService.PRESET_KEYS.forEach{key->val preset=c.presets[key]?.obj();Text("Preset $key · ${preset?.s("formation")?:"Empty"}",fontWeight=FontWeight.Bold);if(preset!=null)Text(preset.a("wingmen").joinToString {vm.catalog.plane(it.int()).name}.ifEmpty{"No wingmen"},color=Muted);Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){OutlinedButton(onClick={if(preset==null)vm.savePreset(key) else pendingPreset=key},modifier=Modifier.weight(1f)){Text("Save")};Button(onClick={vm.loadPreset(key)},enabled=preset!=null,modifier=Modifier.weight(1f)){Text("Load")};TextButton(onClick={vm.deletePreset(key)},enabled=preset!=null){Text("Clear")}}}}
        if(issue==null)Tile {Text("Combined squadron ratings",style=MaterialTheme.typography.titleLarge);vm.service.engine.squad(vm.service.decks(c),c.formation).forEach{(k,v)->StatLine(k,v,128.0)}}
    }
}
@Composable private fun AircraftEditor(c:Career,vm:CareerViewModel,id:Int,back:()->Unit)=ScrollScreen {
    val p=vm.catalog.plane(id);val slots=c.slots(p);val weight=slots.sumOf{vm.catalog.card(it).weight}
    TextButton(onClick=back){Text("‹ Squadron")};Section(p.name,if(id==c.active)"Leader loadout" else if(id in c.wingmen)"Wingman loadout" else "Reserve loadout")
    Tile{AircraftArt(p);Text("Hull ${p.hull-c.damage(id)}/${p.hull} · Mastery ${c.mastery(id)}/10");Text("${c.record(id).i("sorties")} sorties · ${c.record(id).i("wins")} wins",color=Muted);Button(onClick={vm.repair(id)},enabled=c.damage(id)>0&&c.credits>=2*c.damage(id),modifier=Modifier.fillMaxWidth()){Text("Repair · ${2*c.damage(id)} CR")}}
    Tile{Text("Loadout",style=MaterialTheme.typography.titleLarge);Text("Slots ${slots.size}/${p.slots} · Payload $weight/${p.capacity}",color=Cyan);LinearProgressIndicator(progress={weight.toFloat()/p.capacity},modifier=Modifier.fillMaxWidth());if(slots.isEmpty())Text("No cards equipped",color=Muted);slots.forEachIndexed{i,cardId->val card=vm.catalog.card(cardId);Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(card.name);Text("${label(card.category)} · Weight ${card.weight}",color=Muted,style=MaterialTheme.typography.labelSmall)};TextButton(onClick={vm.remove(i,id)}){Text("Remove")}}};HorizontalDivider();Text("Available inventory",fontWeight=FontWeight.Bold)
        val usage=if(id in c.squadIds)vm.service.usage(c) else slots.groupingBy{it}.eachCount()
        vm.catalog.cards.filter{it.category in listOf("weapons","equipment")&&(c.inventory[it.id]?:0)>0}.forEach{card->val remaining=(c.inventory[card.id]?:0)-(usage[card.id]?:0);val compatible=card.category=="equipment"||card.id in p.compatible;val fits=compatible&&slots.size<p.slots&&weight+card.weight<=p.capacity&&remaining>0;Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(card.name);Text("$remaining available · Weight ${card.weight}${if(!compatible)" · Incompatible" else ""}",style=MaterialTheme.typography.labelSmall,color=Muted)};OutlinedButton(onClick={vm.add(card.id,id)},enabled=fits){Text("Add")}}}
    }
    Tile{Text("Adjusted ratings",style=MaterialTheme.typography.titleLarge);Text(if(id==c.active)"Includes selected leader crew" else "No leader crew bonuses",color=Muted);vm.service.deck(c,id).stats.forEach{(k,v)->StatLine(k,v)}}
}
@Composable private fun CrewPicker(title:String,id:Int,cards:List<Card>,pick:(Int)->Unit){Text(title,color=Cyan);FilterChip(selected=id==-1,onClick={pick(-1)},label={Text("None")});cards.forEach{p->FilterChip(selected=id==p.index,onClick={pick(p.index)},label={Text("${p.name} · ${p.definition.s("effect")}")})}}
@Composable private fun MissionsScreen(c:Career,vm:CareerViewModel){
    var picker by rememberSaveable {mutableStateOf(false)};var showCampaign by rememberSaveable {mutableStateOf(false)}
    if(picker){PlanePicker(vm.catalog,"Choose practice opponent",{picker=false;vm.prepare(it)},{picker=false});return}
    if(showCampaign){CampaignScreen(c,vm){showCampaign=false};return}
    ScrollScreen {
        Section("Mission operations","Prepare · preview · simulate · debrief")
        val issue=vm.service.deploymentIssue(c);val duelIssue=vm.service.deploymentIssue(c,true);val ready=issue==null
        Tile { Text("${c.formation.uppercase()} · ${c.squadIds.size}/4 AIRCRAFT",color=Cyan);c.squadIds.forEachIndexed{i,id->val p=vm.catalog.plane(id);Text("${if(i==0)"Leader" else "Wingman $i"} · ${p.name} · ${p.hull-c.damage(id)}/${p.hull}")};if(issue!=null)Text(issue,color=Gold) }
        DifficultyTile(c,vm)
        Tile { Text("Campaign Command",style=MaterialTheme.typography.titleLarge);Text("${c.chapter}/50 completed · 10 chapters",color=Cyan);LinearProgressIndicator(progress={c.chapter/50f},modifier=Modifier.fillMaxWidth());Text(if(c.chapter==50) "Campaign complete · replay any mission" else "Next: ${vm.catalog.missions[c.chapter].s("name")}");Button(onClick={showCampaign=true},modifier=Modifier.fillMaxWidth()){Text("Open campaign")} }
        Tile {Text("Repeatable patrol",style=MaterialTheme.typography.titleLarge);Text("Air superiority · Clear weather · ${vm.catalog.missions[0].i("contacts")} contact");Text("Career rewards once per mission; damage and mastery for every deployed aircraft.",color=Muted);Button(onClick={vm.prepare()},enabled=ready,modifier=Modifier.fillMaxWidth()){Text("Preview patrol")} }
        Tile {Text("Practice duel",style=MaterialTheme.typography.titleLarge);Text("One leader against any of 220 stock aircraft. No career rewards, damage or experience.");if(duelIssue!=null)Text(duelIssue,color=Gold);Button(onClick={picker=true},enabled=duelIssue==null,modifier=Modifier.fillMaxWidth()){Text("Choose opponent")} }
    }
}
@Composable private fun DifficultyTile(c:Career,vm:CareerViewModel)=Tile {
    Text("Operation difficulty",style=MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("Normal","Hard","Elite").forEachIndexed{i,name->FilterChip(selected=c.difficulty==i+1,onClick={vm.setDifficulty(i+1)},label={Text(name)})}}
    Text("Campaign and patrol challenge +${7*(c.difficulty-1)} · duel unchanged · rewards unchanged",color=Muted,style=MaterialTheme.typography.bodySmall)
}
@Composable private fun CampaignScreen(c:Career,vm:CareerViewModel,back:()->Unit){
    var chapter by rememberSaveable {mutableStateOf(minOf(10,c.chapter/5+1))}
    val issue=vm.service.deploymentIssue(c)
    LazyColumn(Modifier.fillMaxSize().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        item {TextButton(onClick=back){Text("‹ Operations")};Section("Campaign Command","${c.chapter}/50 missions cleared · ${c.chapter/5}/10 chapters complete")}
        item {LinearProgressIndicator(progress={c.chapter/50f},modifier=Modifier.fillMaxWidth())}
        item {DifficultyTile(c,vm)}
        item {Tile {Row(verticalAlignment=Alignment.CenterVertically){OutlinedButton(onClick={chapter--},enabled=chapter>1){Text("‹")};Text("Chapter $chapter / 10",Modifier.weight(1f),fontWeight=FontWeight.Bold,textAlign=androidx.compose.ui.text.style.TextAlign.Center);OutlinedButton(onClick={chapter++},enabled=chapter<10){Text("›")}};Text("${(c.chapter-(chapter-1)*5).coerceIn(0,5)}/5 cleared",color=Cyan);if(issue!=null)Text(issue,color=Gold)}}
        items(vm.catalog.missions.filter {it.o("metadata").i("chapter")==chapter},key={it.s("id")}) { row ->
            val i=row.i("index");val meta=row.o("metadata");val mission=vm.service.engine.campaign(i,c.difficulty,c.raw.o("war").o("rivals"));val record=c.campaignRecord(i);val cleared=i<c.chapter;val unlocked=i<=c.chapter
            Tile {
                Text("MISSION ${i+1} · ${if(cleared)"CLEARED" else if(unlocked)"AVAILABLE" else "LOCKED"}",color=if(cleared)Green else if(unlocked)Cyan else Muted,style=MaterialTheme.typography.labelSmall)
                Text(mission.name,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                Text("${mission.kind} · ${mission.weather} · ${mission.contacts} contacts",color=Muted)
                Text("Challenge ${fmt(mission.challenge)}"+(if(mission.ace.isNotEmpty()) " · Ace: ${mission.ace}" else "")+(if(mission.reinforcement) " · Reinforcements" else ""))
                meta["reward"]?.int()?.let {reward->Text("${if(cleared)"First-clear reward processed" else "First-clear reward"}: ${vm.catalog.plane(reward).name}",color=Gold)}
                if(record.isNotEmpty())Text("Attempts ${record.i("attempts")} · Wins ${record.i("wins")} · Best ${record.s("best_rank")} · Last ${record.s("last_rank")}",color=Muted)
                Button(onClick={vm.prepareCampaign(i)},enabled=unlocked && issue==null,modifier=Modifier.fillMaxWidth()){Text(if(cleared)"Replay mission" else if(unlocked)"Preview mission" else "Locked · clear previous mission")}
            }
        }
    }
}
@Composable private fun PreviewScreen(d:Deployment,catalog:Catalog,run:()->Unit,back:()->Unit)=ScrollScreen{
    TextButton(onClick=back){Text("‹ Operations")};Section(d.mission.name,"${d.mission.kind} · ${d.mission.weather}")
    if(d.mission.campaignIndex!=null)Tile { Text("CAMPAIGN · MISSION ${d.mission.campaignIndex!!+1}",color=Cyan);Text("${listOf("Normal","Hard","Elite")[d.mission.difficulty-1]} · ${d.mission.contacts} contacts");if(d.mission.ace.isNotEmpty())Text("Ace encounter: ${d.mission.ace}",color=Gold);if(d.mission.reinforcement)Text("Reinforcements · +4 challenge",color=Gold) }
    Tile{Text("ESTIMATED SUCCESS",color=Muted,style=MaterialTheme.typography.labelMedium);Text(percent(d.preview.probability),style=MaterialTheme.typography.displaySmall,color=Green,fontWeight=FontWeight.Bold);LinearProgressIndicator(progress={d.preview.probability.toFloat()},modifier=Modifier.fillMaxWidth().height(8.dp),color=Green);Text("Your rating ${fmt(d.preview.rating)} · Challenge ${fmt(d.preview.challenge)}");Text("At least three of five phases must succeed.",color=Muted)}
    Tile{Text("${d.formation} · ${d.decks.size} aircraft",style=MaterialTheme.typography.titleLarge);d.decks.forEachIndexed{i,deck->Text("${if(i==0)"Leader" else "Wingman $i"} · ${catalog.plane(deck.id).name} · Hull ${deck.hull-deck.damage}/${deck.hull}")}}
    Tile{Text("Five-phase forecast",style=MaterialTheme.typography.titleLarge);d.preview.phases.forEach{p->Row(verticalAlignment=Alignment.CenterVertically){Text(p.name,Modifier.weight(1f));Text(percent(p.probability),color=Cyan,fontWeight=FontWeight.Bold)};LinearProgressIndicator(progress={p.probability.toFloat()},modifier=Modifier.fillMaxWidth());Text("Rating ${fmt(p.rating)} / target ${fmt(p.target)}",style=MaterialTheme.typography.labelSmall,color=Muted)}}
    Text(if(d.mission.duel)"Practice only. Nothing changes in your career." else "Outcome and rewards are saved before the animation begins.",color=Muted);Button(onClick=run,modifier=Modifier.fillMaxWidth()){Text("SIMULATE MISSION")}
}
@Composable private fun DebriefScreen(d:Debrief,phases:List<String>,back:()->Unit){
    var shown by rememberSaveable(d.id){mutableStateOf(if(d.replay)5 else 0)}
    LaunchedEffect(d.id){while(shown<5){delay(330);shown++}}
    ScrollScreen{Section("Mission debrief",d.name);Tile{Text(if(shown<5)"RESOLVING REPORT" else if(d.passes.count{it}>=3)"MISSION SUCCESS" else "MISSION DEFEAT",color=if(shown<5)Cyan else if(d.passes.count{it}>=3)Green else MaterialTheme.colorScheme.error,fontWeight=FontWeight.Bold);if(shown==5)Text("${d.rank} RANK",style=MaterialTheme.typography.displaySmall,color=Gold);phases.forEachIndexed{i,p->Row(verticalAlignment=Alignment.CenterVertically){Text(p,Modifier.weight(1f));Text(if(i>=shown)"PENDING" else if(d.passes[i])"PASSED" else "FAILED",color=if(i>=shown)Muted else if(d.passes[i])Green else MaterialTheme.colorScheme.error,fontWeight=FontWeight.Bold)}}}
        if(shown<5)OutlinedButton(onClick={shown=5},modifier=Modifier.fillMaxWidth()){Text("Skip animation")}
        if(shown>=5){Tile{Text(if(d.duel)"Practice result · no career changes" else "Career rewards",style=MaterialTheme.typography.titleLarge);Text("+${d.credits} credits · +${d.scrap} scrap",color=Gold);d.campaignMessage?.let {Text(it,color=Cyan)};Text("${d.formation} · ${d.aircraft.size} aircraft",color=Cyan);d.aircraft.forEachIndexed{i,a->Text("${if(i==0)"Leader" else "Wingman $i"} · ${a.name} · Hull ${a.hull-a.damage}/${a.hull}",color=if(a.damage>=a.hull)MaterialTheme.colorScheme.error else Muted)};if(!d.duel)Text("Result committed to your local career.",color=Green)};Button(onClick=back,modifier=Modifier.fillMaxWidth()){Text("Return to command")}}
    }
}
@Composable private fun SettingsScreen(export:()->Unit,restore:()->Unit)=ScrollScreen{Section("Settings & career backup","Native Android v0.4.0");Tile{Text("Local career",style=MaterialTheme.typography.titleLarge);Text("Automatic atomic saves. Export a JSON backup before installing updates or changing devices.");Button(onClick=export,modifier=Modifier.fillMaxWidth()){Text("Export JSON backup")};OutlinedButton(onClick=restore,modifier=Modifier.fillMaxWidth()){Text("Restore JSON backup")}};Tile{Text("Offline gameplay",style=MaterialTheme.typography.titleLarge);Text("400 cards · 220 aircraft · 110 classified projects · 50 playable campaign missions · 13 scoring profiles");Text("No account, real-money purchases, internet permission or game engine.");Text("Role artwork is illustrative. All aircraft values are fictional gameplay ratings.",color=Muted);Text("v0.4.0: 50 playable campaign missions, first-clear rewards, difficulty, persistent records, supply packs, squadrons, patrols, duels and repairs. Classified unlocks and theater arrive later.",color=Muted)}}

@Composable private fun MarketScreen(c:Career,vm:CareerViewModel,open:(String)->Unit) {
    var section by rememberSaveable { mutableStateOf("Packs") }
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("All") }
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    var reveal by rememberSaveable { mutableStateOf(false) }
    val economy=vm.economy
    val lastPack=economy.lastPack(c)
    pending?.let { action ->
        val id=action.substringAfter('|',"")
        val card=vm.catalog.byId[id]
        val message=when {
            action=="pack" -> "Spend 500 credits to receive three random cards? Duplicate aircraft convert into 10 scrap each."
            action.startsWith("buy|") && card!=null -> "Purchase ${card.name} for ${economy.price(card)} credits?"
            action.startsWith("recycle|") && card!=null -> "Recycle one copy of ${card.name} for ${economy.recycleValue(card)} scrap?"
            else -> "Unknown transaction"
        }
        AlertDialog(onDismissRequest={pending=null},title={Text("Confirm transaction")},text={Text(message)},confirmButton={TextButton(onClick={pending=null;when {action=="pack"->{vm.openPack();reveal=true};action.startsWith("buy|")->vm.buy(id);action.startsWith("recycle|")->vm.recycle(id)}}){Text("Confirm")}},dismissButton={TextButton(onClick={pending=null}){Text("Cancel")}})
    }
    Column(Modifier.fillMaxSize().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Section("Supply & procurement","${c.credits} credits · ${c.scrap} scrap · Offline economy")
        LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){items(listOf("Packs","Dealership","Cards","Recycle")){name->FilterChip(selected=section==name,onClick={section=name;query=""},label={Text(name)})}}
        when(section) {
            "Packs" -> LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                item { Tile {
                    Text("TACTICAL SUPPLY PACK",color=Cyan,fontWeight=FontWeight.Bold)
                    Box(Modifier.fillMaxWidth().height(130.dp).background(Navy,RoundedCornerShape(10.dp)).border(2.dp,Cyan,RoundedCornerShape(10.dp)),contentAlignment=Alignment.Center){Column(horizontalAlignment=Alignment.CenterHorizontally){Text("AIRCOMBAT",color=Cyan,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.ExtraBold);Text("3 CARDS / SERIES 01",color=Muted)}}
                    Text("3 cards · 500 credits",style=MaterialTheme.typography.titleLarge)
                    Text("All six categories are equally likely before the rarity roll. Classified aircraft are research-only. Duplicate aircraft convert to scrap.",color=Muted)
                    Button(onClick={pending="pack"},enabled=c.credits>=Economy.PACK_COST,modifier=Modifier.fillMaxWidth()){Text("Open supply pack · 500 CR")}
                    if(c.credits<Economy.PACK_COST)Text("Earn more credits in repeatable patrols.",color=Gold)
                    if(lastPack.isNotEmpty()&&!reveal)OutlinedButton(onClick={reveal=true},modifier=Modifier.fillMaxWidth()){Text("Review last pack")}
                } }
                if(reveal&&lastPack.isNotEmpty()) {
                    item {Text("LAST PACK CONTENTS",color=Cyan,fontWeight=FontWeight.Bold);Text("Already saved to your career. Reviewing cannot grant cards again.",color=Muted,style=MaterialTheme.typography.bodySmall)}
                    items(lastPack.size){i->val grant=lastPack[i];val card=vm.catalog.card(grant.cardId);var visible by remember(c.revision,i){mutableStateOf(false)};LaunchedEffect(c.revision,i){delay(200L+i*200L);visible=true};Tile(Modifier.border(1.dp,rarity(card),RoundedCornerShape(12.dp))){if(visible){Text(card.rarityName.uppercase(),color=rarity(card),fontWeight=FontWeight.Bold);if(card.category=="planes")AircraftArt(card);Text(card.name,style=MaterialTheme.typography.titleLarge);Text(if(grant.duplicateAircraft)"Duplicate aircraft · +10 scrap" else "Added to collection",color=Green);TextButton(onClick={open(card.id)}){Text("Inspect card")}}else Text("Revealing card ${i+1}…",color=Muted)}}
                }
            }
            "Dealership" -> LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                item {Text("12 standard aircraft · rotation changes after each career sortie.",color=Muted)}
                items(economy.dealership(c),key={it.id}){card->MarketCard(card,c,vm,{open(card.id)},{pending="buy|${card.id}"},false)}
            }
            else -> {
                OutlinedTextField(query,{query=it},label={Text("Search cards")},singleLine=true,modifier=Modifier.fillMaxWidth())
                LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){items(listOf("All","weapons","equipment","pilots","support","maneuvers")){name->FilterChip(selected=category==name,onClick={category=name},label={Text(label(name))})}}
                val cards=vm.catalog.cards.filter { card -> card.category!="planes" && (category=="All"||card.category==category) && "${card.name} ${card.id} ${card.rarityName}".contains(query,true) && (section!="Recycle"||(c.inventory[card.id]?:0)>1) }
                Text(if(section=="Recycle")"Extra copies only · preserve saved loadouts" else "${cards.size} cards available for direct purchase",color=Muted,style=MaterialTheme.typography.bodySmall)
                LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    if(cards.isEmpty())item{Tile{Text("No matching cards")}}
                    items(cards,key={it.id}){card->val recycling=section=="Recycle";MarketCard(card,c,vm,{open(card.id)},{pending="${if(recycling)"recycle" else "buy"}|${card.id}"},recycling)}
                }
            }
        }
    }
}
@Composable private fun MarketCard(card:Card,c:Career,vm:CareerViewModel,inspect:()->Unit,action:()->Unit,recycling:Boolean) {
    val economy=vm.economy
    val copies=if(card.category=="planes")if(card.index in c.owned)1 else 0 else c.inventory[card.id]?:0
    val enabled=if(recycling)economy.canRecycle(c,card) else economy.canBuy(c,card)
    Tile {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)){Text(card.rarityName.uppercase(),color=rarity(card),style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold);Text(card.name,fontWeight=FontWeight.Bold);Text("${label(card.category)} · Owned $copies",color=Muted,style=MaterialTheme.typography.bodySmall)}
            if(card.category=="planes")Box(Modifier.width(100.dp)){AircraftArt(card)}
        }
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick=inspect,modifier=Modifier.weight(1f)){Text("Inspect")}
            Button(onClick=action,enabled=enabled,modifier=Modifier.weight(1f)){Text(if(recycling)"Recycle +${economy.recycleValue(card)} SC" else if(card.category=="planes"&&copies>0)"Owned" else "Buy ${economy.price(card)} CR")}
        }
        if(recycling&&!enabled)Text("Copies reserved by loadout / squadron",color=Gold,style=MaterialTheme.typography.labelSmall)
    }
}
