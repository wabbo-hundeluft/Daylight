package app.daylight

import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

@Composable internal fun LibraryStrip(vm:Model) {
    val tap=touch()
    Column {
        Row(Modifier.fillMaxWidth().padding(start=8.dp),verticalAlignment=Alignment.CenterVertically) {
            Copy(words("Collection","Sammlung"),20,true,modifier=Modifier.weight(1f))
            TextButton({ tap();vm.gallery=true }) {
                Copy(words("Switch wallpaper","Wallpaper wechseln"),14,true)
            }
        }
        LazyRow(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            items(vm.collection,key={it.folder.name}) { p ->
                Tile(vm,p,Modifier.width(110.dp),false)
            }
        }
    }
}

@Composable internal fun ColumnScope.CollectionPage(vm:Model,choose:()->Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal=12.dp).heightIn(min=64.dp),
        verticalAlignment=Alignment.CenterVertically) {
        if(vm.current!=null) RoundAction("back",words("Back","Zurück"),vm::back)
        Copy(words("My collection","Meine Sammlung"),26,true,modifier=Modifier.padding(start=10.dp))
    }
    LazyVerticalGrid(GridCells.Adaptive(144.dp),Modifier.weight(1f),
        contentPadding=PaddingValues(18.dp),horizontalArrangement=Arrangement.spacedBy(14.dp),
        verticalArrangement=Arrangement.spacedBy(20.dp)) {
        items(vm.collection,key={it.folder.name}) { p -> Tile(vm,p,Modifier.fillMaxWidth(),true) }
    }
    ImportButton(choose)
}

@Composable internal fun ImportButton(choose:()->Unit) {
    Box(Modifier.padding(start=24.dp,end=24.dp,top=16.dp)) {
        Action(words("Import wallpaper","Wallpaper importieren"),click=choose)
    }
}

@Composable private fun Tile(vm:Model,p:Paper,modifier:Modifier,full:Boolean) {
    val source=remember { MutableInteractionSource() }
    val tap=touch()
    var confirm by remember { mutableStateOf(false) }
    val current=vm.current?.folder==p.folder
    val selected=current && vm.active
    Column(modifier) {
        Box {
            Box(Modifier.fillMaxWidth().aspectRatio(if(full) .76f else 1.12f)
                .press(source).clickable(source,null,role=Role.Button) { tap();vm.open(p) }) {
                Photo(p.image(p.schedule.indices.first()),Modifier.fillMaxSize(),p.crop)
                if(selected) Box(Modifier.padding(6.dp).size(28.dp)
                    .background(MaterialTheme.colorScheme.surface,androidx.compose.foundation.shape.CircleShape),
                    Alignment.Center) { Glyph("check",18) }
            }
            if(full && !current) Box(Modifier.align(Alignment.TopEnd)) {
                RoundAction("remove",words("Remove","Entfernen")+" "+p.title) { confirm=true }
            }
        }
        Text(p.title,Modifier.padding(start=3.dp,top=5.dp),color=ink,fontFamily=dm,
            fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold,fontSize=14.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
    }
    if(confirm) AlertDialog(onDismissRequest={confirm=false},containerColor=MaterialTheme.colorScheme.surface,
        title={ Copy(words("Remove wallpaper?","Wallpaper entfernen?"),20,true) },
        text={ Copy(words("Remove “${p.title}” from this device? The original file stays untouched.",
            "„${p.title}“ aus der Sammlung entfernen? Die Originaldatei bleibt erhalten.")) },
        confirmButton={ TextButton({ tap();confirm=false;vm.remove(p) }) { Copy(words("Remove","Entfernen"),16,true,primary) } },
        dismissButton={ TextButton({ tap();confirm=false }) { Copy(words("Cancel","Abbrechen")) } })
}
