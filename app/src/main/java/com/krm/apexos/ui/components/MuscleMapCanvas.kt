package com.krm.apexos.ui.components

import android.content.Context
import android.graphics.Region
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.krm.apexos.data.MuscleGroup
import org.json.JSONObject
import kotlin.math.min
import kotlin.math.roundToInt

private data class AnatomyViewBox(val x: Float, val y: Float, val width: Float, val height: Float)

private data class ParsedSlugPaths(
    val slug: String,
    val composePaths: List<Path>,
    val regions: List<Region>
)

private data class AnatomyModelData(
    val frontBox: AnatomyViewBox,
    val backBox: AnatomyViewBox,
    val front: Map<String, ParsedSlugPaths>,
    val back: Map<String, ParsedSlugPaths>
)

private object AnatomyAssetStore {
    @Volatile
    private var cached: AnatomyModelData? = null

    fun get(context: Context): AnatomyModelData {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val loaded = loadInternal(context)
            cached = loaded
            return loaded
        }
    }

    private fun loadInternal(context: Context): AnatomyModelData {
        val raw = context.assets.open("anatomy/male_anatomy.json").bufferedReader().use { it.readText() }
        val root = JSONObject(raw)

        fun parseBox(key: String): AnatomyViewBox {
            val o = root.getJSONObject(key)
            return AnatomyViewBox(
                x = o.getDouble("x").toFloat(),
                y = o.getDouble("y").toFloat(),
                width = o.getDouble("width").toFloat(),
                height = o.getDouble("height").toFloat()
            )
        }

        fun parseSide(key: String, clip: Region): Map<String, ParsedSlugPaths> {
            val obj = root.getJSONObject(key)
            val map = linkedMapOf<String, ParsedSlugPaths>()
            val parser = PathParser()
            obj.keys().forEach { slug ->
                val arr = obj.getJSONArray(slug)
                val paths = ArrayList<Path>(arr.length())
                val regions = ArrayList<Region>(arr.length())
                for (i in 0 until arr.length()) {
                    val d = arr.getString(i)
                    parser.clear()
                    val path = parser.parsePathString(d).toPath()
                    paths.add(path)
                    val reg = Region()
                    reg.setPath(path.asAndroidPath(), clip)
                    regions.add(reg)
                }
                map[slug] = ParsedSlugPaths(slug, paths, regions)
            }
            return map
        }

        val frontBox = parseBox("frontViewBox")
        val backBox = parseBox("backViewBox")
        val frontClip = Region(0, 0, 800, 1500)
        val backClip = Region(700, 0, 1500, 1500)
        return AnatomyModelData(
            frontBox = frontBox,
            backBox = backBox,
            front = parseSide("front", frontClip),
            back = parseSide("back", backClip)
        )
    }
}

private val STRUCTURAL_SLUGS = setOf("hair", "head", "neck", "hands", "knees", "ankles", "feet", "serratus", "adductors", "hipFlexors")
private val HIDDEN_UNLESS_ACTIVE_SUBGROUPS = setOf(
    "upperChest", "lowerChest", "frontDeltoid", "rearDeltoid",
    "innerQuad", "outerQuad", "upperAbs", "lowerAbs",
    "upperTrapezius", "lowerTrapezius", "rhomboids"
)

private fun slugToMuscleGroup(slug: String, isFront: Boolean): MuscleGroup? = when (slug) {
    "upperChest" -> MuscleGroup.UPPER_CHEST
    "chest", "lowerChest" -> MuscleGroup.CHEST
    "frontDeltoid" -> MuscleGroup.FRONT_DELTS
    "deltoids" -> MuscleGroup.SIDE_DELTS
    "rearDeltoid", "rotatorCuff" -> MuscleGroup.REAR_DELTS
    "trapezius", "rhomboids", "upperTrapezius", "lowerTrapezius" -> MuscleGroup.UPPER_BACK
    "upperBack" -> MuscleGroup.LATS
    "lowerBack" -> MuscleGroup.LOWER_BACK
    "biceps" -> MuscleGroup.BICEPS
    "triceps" -> MuscleGroup.TRICEPS
    "forearm" -> MuscleGroup.FOREARMS
    "abs", "obliques", "upperAbs", "lowerAbs" -> MuscleGroup.ABS
    "quadriceps", "innerQuad", "outerQuad", "hipFlexors" -> MuscleGroup.QUADS
    "hamstring", "adductors" -> MuscleGroup.HAMSTRINGS
    "gluteal" -> MuscleGroup.GLUTES
    "calves", "tibialis" -> MuscleGroup.CALVES
    else -> if (isFront && slug == "serratus") MuscleGroup.ABS else null
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MuscleMapCanvas(
    primary: List<MuscleGroup> = emptyList(),
    secondary: List<MuscleGroup> = emptyList(),
    weeklySets: Map<MuscleGroup, Double>? = null,
    onMuscleTapped: ((MuscleGroup) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val anatomy = remember { AnatomyAssetStore.get(context) }
    var inspectedMuscle by remember(primary, secondary, weeklySets) { mutableStateOf<MuscleGroup?>(null) }
    val editMode = onMuscleTapped != null

    val neutralMuscle = Color(0xFF64748B)
    val neutralStructure = Color(0xFF475569)
    val neutralHair = Color(0xFF334155)
    val outlineStroke = Color(0xFF0F172A)
    val canvasBg = Color(0xFF111827)

    fun isHighlighted(m: MuscleGroup?): Boolean {
        if (m == null) return false
        return if (weeklySets != null) {
            (weeklySets[m] ?: 0.0) > 0.0
        } else {
            m in primary || m in secondary
        }
    }

    fun fillForSlug(slug: String, isFront: Boolean): Color {
        if (slug == "hair") return neutralHair
        if (slug in STRUCTURAL_SLUGS) return neutralStructure
        val mg = slugToMuscleGroup(slug, isFront) ?: return neutralStructure

        // Special precision rules so sub-muscles don't get drowned out by parent slugs:
        // 1) Chest vs Upper Chest: when UPPER_CHEST is active and CHEST is not, leave lower chest neutral.
        if (slug == "chest" && !isHighlighted(MuscleGroup.CHEST)) return neutralMuscle
        // 2) Side Delts vs Front Delts: when FRONT_DELTS is active without SIDE_DELTS, deltoids outer cap stays neutral;
        //    when SIDE_DELTS is active without FRONT_DELTS, leave frontDeltoid neutral so lateral cap pops.
        if (slug == "deltoids" && !isHighlighted(MuscleGroup.SIDE_DELTS)) return neutralMuscle
        if (slug == "frontDeltoid" && !isHighlighted(MuscleGroup.FRONT_DELTS)) return neutralMuscle
        if (slug == "rearDeltoid" && !isHighlighted(MuscleGroup.REAR_DELTS)) return neutralMuscle

        if (weeklySets != null) {
            val s = weeklySets[mg] ?: 0.0
            return when {
                s >= 10.0 -> Color(0xFF10B981)
                s >= 5.0 -> Color(0xFF3B82F6)
                s > 0.0 -> Color(0xFFF59E0B)
                else -> neutralMuscle
            }
        }
        return when {
            mg in primary -> Color(0xFFEF4444)
            mg in secondary -> Color(0xFFF59E0B)
            else -> neutralMuscle
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Text(
                "Ön Görünüm",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "Arka Görünüm",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(canvasBg)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AnatomySideView(
                viewBox = anatomy.frontBox,
                slugsMap = anatomy.front,
                isFront = true,
                editMode = editMode,
                inspectedMuscle = inspectedMuscle,
                fillForSlug = { fillForSlug(it, true) },
                isSlugActive = {
                    val mg = slugToMuscleGroup(it, true)
                    mg != null && isHighlighted(mg)
                },
                outlineColor = outlineStroke,
                onTapMuscle = { tapped ->
                    if (onMuscleTapped != null) {
                        onMuscleTapped(tapped)
                    } else {
                        inspectedMuscle = if (inspectedMuscle == tapped) null else tapped
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(235.dp)
            )

            AnatomySideView(
                viewBox = anatomy.backBox,
                slugsMap = anatomy.back,
                isFront = false,
                editMode = editMode,
                inspectedMuscle = inspectedMuscle,
                fillForSlug = { fillForSlug(it, false) },
                isSlugActive = {
                    val mg = slugToMuscleGroup(it, false)
                    mg != null && isHighlighted(mg)
                },
                outlineColor = outlineStroke,
                onTapMuscle = { tapped ->
                    if (onMuscleTapped != null) {
                        onMuscleTapped(tapped)
                    } else {
                        inspectedMuscle = if (inspectedMuscle == tapped) null else tapped
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(235.dp)
            )
        }

        if (inspectedMuscle != null) {
            val m = inspectedMuscle!!
            val statusText = if (weeklySets != null) {
                val cnt = weeklySets[m] ?: 0.0
                "Haftalık hacim: ${String.format("%.1f", cnt)} set"
            } else {
                when {
                    m in primary -> "Birincil Hedef Kas"
                    m in secondary -> "İkincil Yardımcı Kas"
                    else -> "Bu harekette ikincil değil"
                }
            }
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Seçili Bölge: ${m.trLabel} • $statusText",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        if (weeklySets == null && (primary.isNotEmpty() || secondary.isNotEmpty())) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                primary.forEach { m ->
                    MuscleLegendChip(label = m.trLabel, color = Color(0xFFEF4444), role = "Birincil")
                }
                secondary.forEach { m ->
                    MuscleLegendChip(label = m.trLabel, color = Color(0xFFF59E0B), role = "İkincil")
                }
            }
        } else {
            Text(
                text = if (weeklySets != null) {
                    "Yeşil: 10+ set • Mavi: 5–9 set • Sarı: 1–4 set (Kaslara dokunup inceleyebilirsin)"
                } else {
                    "Kırmızı: Birincil Hedef • Sarı: İkincil Yardımcı (Dokunarak kas adını gör)"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
private fun MuscleLegendChip(label: String, color: Color, role: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.16f),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(color, CircleShape)
            )
            Text(
                text = "$label ($role)",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun AnatomySideView(
    viewBox: AnatomyViewBox,
    slugsMap: Map<String, ParsedSlugPaths>,
    isFront: Boolean,
    editMode: Boolean,
    inspectedMuscle: MuscleGroup?,
    fillForSlug: (String) -> Color,
    isSlugActive: (String) -> Boolean,
    outlineColor: Color,
    onTapMuscle: (MuscleGroup) -> Unit,
    modifier: Modifier = Modifier
) {
    val drawOrder = remember(slugsMap, isFront) {
        val baseKeys = slugsMap.keys.filter { it !in HIDDEN_UNLESS_ACTIVE_SUBGROUPS }
        val overlayKeys = listOf("upperChest", "frontDeltoid", "rearDeltoid", "rhomboids").filter { it in slugsMap }
        baseKeys + overlayKeys
    }

    Canvas(
        modifier = modifier.pointerInput(viewBox, drawOrder, editMode) {
            detectTapGestures { tap ->
                val w = size.width.toFloat()
                val h = size.height.toFloat()
                if (w <= 0f || h <= 0f) return@detectTapGestures
                val scale = min(w / viewBox.width, h / viewBox.height)
                val ox = (w - viewBox.width * scale) / 2f - viewBox.x * scale
                val oy = (h - viewBox.height * scale) / 2f - viewBox.y * scale
                val vx = ((tap.x - ox) / scale).roundToInt()
                val vy = ((tap.y - oy) / scale).roundToInt()

                // Hit-test top-most layer first
                for (slug in drawOrder.asReversed()) {
                    val entry = slugsMap[slug] ?: continue
                    val mg = slugToMuscleGroup(slug, isFront) ?: continue
                    val editableSubgroup = editMode && slug in setOf("upperChest", "frontDeltoid", "rearDeltoid", "rhomboids")
                    if (!editableSubgroup && slug in HIDDEN_UNLESS_ACTIVE_SUBGROUPS && !isSlugActive(slug)) continue
                    if (entry.regions.any { it.contains(vx, vy) }) {
                        onTapMuscle(mg)
                        return@detectTapGestures
                    }
                }
            }
        }
    ) {
        val scale = min(size.width / viewBox.width, size.height / viewBox.height)
        val translateX = (size.width - viewBox.width * scale) / 2f - viewBox.x * scale
        val translateY = (size.height - viewBox.height * scale) / 2f - viewBox.y * scale
        val strokePx = 1.6f

        withTransform({
            translate(left = translateX, top = translateY)
            scale(scaleX = scale, scaleY = scale, pivot = androidx.compose.ui.geometry.Offset.Zero)
        }) {
            for (slug in drawOrder) {
                val entry = slugsMap[slug] ?: continue
                val active = isSlugActive(slug)
                val drawDeltoidMask = slug == "frontDeltoid" && isSlugActive("deltoids")
                val drawEditSubgroup = editMode && slug in setOf("upperChest", "frontDeltoid", "rearDeltoid")
                if (slug in HIDDEN_UNLESS_ACTIVE_SUBGROUPS && !active && !drawDeltoidMask && !drawEditSubgroup) {
                    continue
                }
                val fill = fillForSlug(slug)
                val mg = slugToMuscleGroup(slug, isFront)
                val isSelected = mg != null && mg == inspectedMuscle
                val border = if (isSelected) Color.White else outlineColor
                val borderW = if (isSelected) 4.0f else strokePx
                val outlineOnly = !active && !drawDeltoidMask && drawEditSubgroup

                entry.composePaths.forEach { path ->
                    if (!outlineOnly) {
                        drawPath(path = path, color = fill)
                    }
                    drawPath(path = path, color = border, style = Stroke(width = borderW))
                }
            }
        }
    }
}
