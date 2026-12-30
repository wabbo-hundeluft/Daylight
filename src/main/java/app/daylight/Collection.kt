package app.daylight

import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

@Composable internal fun ColumnScope.CollectionPage(vm:Model,choose:()->Unit,updateAvailable:Boolean,updates:()->Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal=12.dp).heightIn(min=82.dp),
        verticalAlignment=Alignment.CenterVertically) {
        if(vm.current!=null) RoundAction("back",words("Back","Zurück"),vm::back)
        Copy(words("My collection","Meine Sammlung"),26,true,modifier=Modifier.weight(1f).padding(start=12.dp))

    }
    if(updateAvailable) UpdateLink(Modifier.align(Alignment.CenterHorizontally),updates)
    LazyColumn(Modifier.weight(1f),contentPadding=PaddingValues(horizontal=24.dp,vertical=8.dp)) {
        items(vm.collection,key={it.folder.name}) { p -> LibraryRow(vm,p) }
    }
    Footer(words("Import wallpaper","Wallpaper importieren"),choose)
}

@Composable internal fun Footer(label:String, action:()->Unit) {
    Box(Modifier.padding(start=24.dp,end=24.dp,top=24.dp)) { Action(label,click=action) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable private fun LibraryRow(vm:Model,p:Paper) {
    val source=remember { MutableInteractionSource() }
    val tap=touch()
    var confirm by remember { mutableStateOf(false) }
    val current=vm.current?.folder==p.folder
    val isActive=current && vm.active
    val remove=words("Remove wallpaper","Wallpaper entfernen")
    val activeLabel=words("Active","Aktiv")
    Row(Modifier.fillMaxWidth().press(source)
        .semantics(mergeDescendants=true) { if(isActive) stateDescription=activeLabel }
        .combinedClickable(interactionSource=source,indication=null,role=Role.Button,
            onLongClickLabel=if(current) null else remove,
            onLongClick=if(current) null else ({ tap();confirm=true }),
            onClick={ tap();vm.open(p) }).padding(vertical=14.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(20.dp)) {
        Photo(p.image(p.schedule.indices.first()),Modifier.size(76.dp,92.dp),p.crop,12)
        Text(p.title,Modifier.weight(1f),color=ink,fontFamily=dm,
            fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold,fontSize=18.sp,
            lineHeight=24.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
        if(isActive) Glyph("check",20)
    }
    if(confirm) AlertDialog(onDismissRequest={confirm=false},containerColor=MaterialTheme.colorScheme.surface,
        title={ Copy(words("Remove wallpaper?","Wallpaper entfernen?"),20,true) },
        text={ Copy(words("Remove “${p.title}” from this device? The original file stays untouched.",
            "„${p.title}“ aus der Sammlung entfernen? Die Originaldatei bleibt erhalten.")) },
        confirmButton={ TextButton({ tap();confirm=false;vm.remove(p) }) { Copy(words("Remove","Entfernen"),16,true,primary) } },
        dismissButton={ TextButton({ tap();confirm=false }) { Copy(words("Cancel","Abbrechen")) } })
}
