package com.ccos.retro.event

import android.content.res.Resources
import android.util.Log
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import com.ccos.retro.data.LaunchSnapshot
import com.ccos.retro.skin.TelemetrySkin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Shared side-view silhouette. Wallpaper and MCC call [draw].
 * One tangent-ogive nose/body primitive. No circle noses, no dual-peak, no needle SRBs.
 */
object VehicleDraw {

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()



    // Stamp 73/74: host Resources for Darren vehicle_* art (all families).
    @Volatile private var hostResources: Resources? = null
    @Volatile private var hostPackage: String? = null
    private val artCache = HashMap<String, Bitmap?>()
    private val artTried = HashSet<String>()
    // Stamp 97: one-time alpha bbox per mask name (no per-frame getPixel).
    private val maskAlphaBBox = HashMap<String, Rect>()

    fun bindHost(resources: Resources, packageName: String) {
        if (hostResources === resources && hostPackage == packageName) return
        hostResources = resources
        hostPackage = packageName
        artCache.clear()
        artTried.clear()
        maskAlphaBBox.clear()
    }


    fun lampAlpha(c: Int, lamp: Float, alpha: Float): Int {
        val a = (Color.alpha(c) * lamp.coerceIn(0.15f, 1f) * alpha.coerceIn(0f, 1f)).toInt().coerceIn(0, 255)
        return Color.argb(a, Color.red(c), Color.green(c), Color.blue(c))
    }

    fun draw(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        launch: LaunchSnapshot,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        skin: TelemetrySkin.Tokens,
        lamp: Float,
        alpha: Float
    ) {
        if (h < 8f || alpha < 0.04f) return
        try {
        val heat = FlightProfiles.plasmaHeat(launch, tSec, stage)
        if (heat > 0.04f) {
            plasma(canvas, cx, baseY - h, baseY, h * 0.12f, heat, alpha, stage == 1)
        }
        when (val fam = VehicleCatalog.drawFamily(launch)) {
            "f9", "zq" -> {
                val artId = if (fam == "zq") "zq" else "f9"
                if (!drawArtThenCoreTanks(artId, canvas, cx, baseY, h, tSec, stage, separated, false, lamp, alpha, launch, cores = 1))
                    cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
            }
            "fh" -> {
                if (!drawArtThenCoreTanks("fh", canvas, cx, baseY, h, tSec, stage, separated, false, lamp, alpha, launch, cores = 3))
                    cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
            }
            "sls" -> {
                if (!drawArtThenCoreTanks("sls", canvas, cx, baseY, h, tSec, stage, separated, false, lamp, alpha, launch))
                    cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
            }
            "soyuz" -> {
                if (!drawArtThenCoreTanks("soyuz", canvas, cx, baseY, h, tSec, stage, separated, false, lamp, alpha, launch))
                    cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
            }
            "starship" -> {
                if (!drawArtThenCoreTanks("starship", canvas, cx, baseY, h, tSec, stage, separated, true, lamp, alpha, launch))
                    cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
            }
            "electron" -> electronArt(canvas, cx, baseY, h, tSec, stage, separated, skin, lamp, alpha, launch)
            "glenn" -> {
                if (!drawArtThenCoreTanks("glenn", canvas, cx, baseY, h, tSec, stage, separated, true, lamp, alpha, launch))
                    cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
            }
            "ariane" -> {
                if (!drawArtThenCoreTanks("ariane", canvas, cx, baseY, h, tSec, stage, separated, false, lamp, alpha, launch))
                    cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
            }
            "lm5" -> {
                if (!drawArtThenLmTanks("lm5", canvas, cx, baseY, h, tSec, stage, separated, true, lamp, alpha, launch))
                    cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
            }
            "cz8a" -> cz8a(canvas, cx, baseY, h, tSec, stage, separated, skin, lamp, alpha, launch)
            "cz6a" -> cz6a(canvas, cx, baseY, h, tSec, stage, separated, skin, lamp, alpha, launch)
            "sr75" -> {
                if (!drawArtThenCoreTanks("sr75", canvas, cx, baseY, h, tSec, stage, separated, false, lamp, alpha, launch))
                    cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
            }
            "nuri" -> {
                if (!drawArtThenCoreTanks("nuri", canvas, cx, baseY, h, tSec, stage, separated, false, lamp, alpha, launch))
                    cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
            }
            "cz12" -> cz12(canvas, cx, baseY, h, tSec, stage, separated, skin, lamp, alpha, launch)
            "cz2d" -> cz2d(canvas, cx, baseY, h, tSec, stage, separated, skin, lamp, alpha, launch)
            "kz11" -> kz11(canvas, cx, baseY, h, tSec, stage, separated, skin, lamp, alpha, launch)
            "zq3" -> zq3(canvas, cx, baseY, h, tSec, stage, separated, skin, lamp, alpha, launch)
            "gravity1" -> gravity1(canvas, cx, baseY, h, tSec, stage, separated, skin, lamp, alpha, launch)
            "kinetica1" -> kinetica1(canvas, cx, baseY, h, tSec, stage, separated, skin, lamp, alpha, launch)
            "pallas1" -> pallas1(canvas, cx, baseY, h, tSec, stage, separated, skin, lamp, alpha, launch)
            "lm" -> {
                if (!drawArtThenLmTanks("lm", canvas, cx, baseY, h, tSec, stage, separated, false, lamp, alpha, launch))
                    cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
            }
            "h3" -> {
                if (!drawArtThenCoreTanks("h3", canvas, cx, baseY, h, tSec, stage, separated, false, lamp, alpha, launch))
                    cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
            }
            "lvm3", "isro" -> {
                if (!drawArtThenCoreTanks(fam, canvas, cx, baseY, h, tSec, stage, separated, false, lamp, alpha, launch))
                    cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
            }
            "vulcan" -> {
                if (!drawArtThenCoreTanks("vulcan", canvas, cx, baseY, h, tSec, stage, separated, true, lamp, alpha, launch))
                    cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
            }
            "atlas" -> {
                if (!drawArtThenCoreTanks("atlas", canvas, cx, baseY, h, tSec, stage, separated, false, lamp, alpha, launch))
                    cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
            }
            "firefly" -> {
                if (!drawArtThenCoreTanks("firefly", canvas, cx, baseY, h, tSec, stage, separated, false, lamp, alpha, launch))
                    cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
            }
            "proton" -> {
                if (!drawArtThenCoreTanks("proton", canvas, cx, baseY, h, tSec, stage, separated, false, lamp, alpha, launch))
                    cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
            }
            else -> {
                if (!drawArtThenCoreTanks("generic", canvas, cx, baseY, h, tSec, stage, separated, false, lamp, alpha, launch))
                    cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
            }
        }
        if (VehicleCatalog.needsUpdate(launch)) {
            bookGap(canvas, cx, baseY - h * 0.55f, h, skin, lamp)
        }
        } catch (t: Throwable) {
            Log.e("LRT82", "VehicleDraw.draw", t)
        }
    }

    /** Stamp 74: Darren art translucent shell, then tanks() burn on top. Never skip burn. */
    private fun cz8a(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        skin: TelemetrySkin.Tokens,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot
    ) {
        if (drawArtThenLmTanks("cz8a", canvas, cx, baseY, h, tSec, stage, separated, false, lamp, alpha, launch)) return
        cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
    }

    /** tip139: CZ-6A / Long March 6A kerolox+SRB GOLD pack (vehicle_cz6a_*). */
    private fun cz6a(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        skin: TelemetrySkin.Tokens,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot
    ) {
        if (drawArtThenLmTanks("cz6a", canvas, cx, baseY, h, tSec, stage, separated, false, lamp, alpha, launch)) return
        cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
    }

    /** Stamp 114: CZ-12 / Long March 12 kerolox pack (vehicle_cz12_*). No propane pills. */
    private fun cz12(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        skin: TelemetrySkin.Tokens,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot
    ) {
        if (drawArtThenLmTanks("cz12", canvas, cx, baseY, h, tSec, stage, separated, false, lamp, alpha, launch)) return
        cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
    }

    
    /** Stamp 117: CZ-2D / Long March 2D hypergol pack (vehicle_cz2d_*). No propane pills. */
    private fun cz2d(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        skin: TelemetrySkin.Tokens,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot
    ) {
        if (drawArtThenLmTanks("cz2d", canvas, cx, baseY, h, tSec, stage, separated, false, lamp, alpha, launch)) return
        cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
    }

    /** Stamp 117: Kuaizhou-11 all-solid pack (vehicle_kz11_*). Grain=fuel; ox empty. No propane pills. */
    private fun kz11(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        skin: TelemetrySkin.Tokens,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot
    ) {
        if (drawArtThenLmTanks("kz11", canvas, cx, baseY, h, tSec, stage, separated, false, lamp, alpha, launch)) return
        cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
    }

    
    /** Stamp 118: Zhuque-3 methalox pack (vehicle_zq3_*). Not F9 art. No propane pills. */
    private fun zq3(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        skin: TelemetrySkin.Tokens,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot
    ) {
        if (drawArtThenLmTanks("zq3", canvas, cx, baseY, h, tSec, stage, separated, false, lamp, alpha, launch)) return
        cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
    }

    
    /** Stamp 119: Orienspace Gravity-1 all-solid pack (vehicle_gravity1_*). Grain ochre; ox empty. No propane pills. */
    private fun gravity1(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        skin: TelemetrySkin.Tokens,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot
    ) {
        if (drawArtThenLmTanks("gravity1", canvas, cx, baseY, h, tSec, stage, separated, false, lamp, alpha, launch)) return
        cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
    }

    
    /** Stamp 120: Electron polished vehicle_electron_* fills (stack MD5 D8AB6A). Continuous stack. */
    private fun electronArt(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        skin: TelemetrySkin.Tokens,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot
    ) {
        if (drawArtThenLmTanks("electron", canvas, cx, baseY, h, tSec, stage, separated, false, lamp, alpha, launch)) return
        // Fallback silhouette helper already named electron(...)
        electron(canvas, cx, baseY, h, tSec, stage, separated, skin, lamp, alpha, launch)
    }


    /** Stamp 125: CAS Space Kinetica-1 all-solid pack (vehicle_kinetica1_*). Grain ochre; ox empty. No propane pills. */
    private fun kinetica1(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        skin: TelemetrySkin.Tokens,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot
    ) {
        if (drawArtThenLmTanks("kinetica1", canvas, cx, baseY, h, tSec, stage, separated, false, lamp, alpha, launch)) return
        cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
    }

    /** Stamp 120: Galactic Energy Pallas-1 kerolox pack (vehicle_pallas1_*). No propane pills. */
    private fun pallas1(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        skin: TelemetrySkin.Tokens,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot
    ) {
        if (drawArtThenLmTanks("pallas1", canvas, cx, baseY, h, tSec, stage, separated, false, lamp, alpha, launch)) return
        cleanSilhouette(canvas, cx, baseY, h, stage, separated, skin, lamp, alpha)
    }

    private fun drawArtThenLmTanks(
        artId: String,
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        wide: Boolean,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot?
    ): Boolean = drawArtWithInsideTankBurns(
        artId, canvas, cx, baseY, h, tSec, stage, separated,
        methalox = false, lamp = lamp, alpha = alpha, launch = launch,
        cores = 1, wide = wide
    )

    private fun drawArtThenCoreTanks(
        artId: String,
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        methalox: Boolean,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot?,
        cores: Int = 1
    ): Boolean = drawArtWithInsideTankBurns(
        artId, canvas, cx, baseY, h, tSec, stage, separated,
        methalox = methalox, lamp = lamp, alpha = alpha, launch = launch,
        cores = cores, wide = false
    )

    /**
     * Stamp 74 FIX: translucent hull/shell readable, then live burn fills CLIPPED
     * inside tank masks / hull profile only — never a dim full-stack overlay.
     */
    private fun drawArtWithInsideTankBurns(
        artId: String,
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        methalox: Boolean,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot?,
        cores: Int,
        wide: Boolean
    ): Boolean {
        // Stamp 90: Darren part packs first. NO full-stack crop-as-sep.
        val assembled = drawAssembledParts(artId, canvas, cx, baseY, h, tSec, stage, separated, methalox, lamp, alpha, launch)
        if (assembled != null) {
            try {
                paintArtPathFlames(
                    canvas, cx, baseY, h, tSec, stage, artId, methalox, alpha, launch,
                    hullDest = assembled.dest, hullSrc = assembled.src
                )
            } catch (t: Throwable) {
                Log.e("LRT88", "art-path flames", t)
            }
            return true
        }
        // Stamp 99 ELON: continuous hull; CONTENT bbox src → fill plate (STACK+STG1+STG2). Letterbox > chop.
        // Stamp 101: STG2 hull = ship/upper/s2 (clean MVac), not wide stack crop.
        // tip151: STG2 prefers _s2 band (not ship+fairing) so plume/hullDest maps to stage exit.
        // firstNonEmptyPart skips sr75 phantom empty s2. f9/starship s2≈ship.
        val hull = if (separated && stage >= 2) {
            firstNonEmptyPart(
                "vehicle_${artId}_s2", "vehicle_${artId}_upper", "vehicle_${artId}_ship"
            )?.second ?: vehicleHullBitmap(artId)
        } else {
            vehicleHullBitmap(artId)
        } ?: return false
        val hullSrc = stageHullSrcRect(artId, hull, stage, separated)
        // tip151: fleet STG box fill — plateCap 0.92 for EVERY catalog family (was 0.55 → underscale).
        // Wide maxSlotW: letterbox via height shrink inside artDestRect; NEVER horizontal hull clip.
        val plateCap = h * 0.92f
        val dest = artDestRect(hull, cx, baseY, h, maxSlotW = plateCap, src = hullSrc)
        val glassA = (alpha * 0.88f).coerceIn(0.55f, 0.95f)
        try {
            val usedMasks = drawStageTankMasks(
                artId, canvas, hullSrc, dest, stage, separated,
                fuelOf(tSec, launch, 1), fuelOf(tSec, launch, 2), methalox, glassA
            )
            if (!usedMasks) {
                val saved = canvas.save()
                canvas.clipRect(dest)
                if (wide || artId == "cz8a" || artId == "cz6a" || artId == "sr75" || artId == "nuri" || artId == "h3" || artId == "cz12" || artId == "cz2d" || artId == "kz11" || artId == "zq3" || artId == "gravity1" || artId == "kinetica1" || artId == "pallas1" || artId == "electron" || artId == "fh" || artId == "lm" || artId == "lm5") {
                    overlayLmTanks(canvas, cx, baseY, h, tSec, stage, separated, wide || artId == "lm5", lamp, glassA, launch)
                } else {
                    overlayCoreTanks(canvas, cx, baseY, h, tSec, stage, separated, methalox, lamp, glassA, launch, cores)
                }
                canvas.restoreToCount(saved)
            }
        } catch (t: Throwable) {
            Log.e("LRT89", "overlay tanks", t)
        }
        drawBitmapSrcInRect(canvas, hull, hullSrc, dest, alpha * 1.0f)
        // Stamp 99: kill baked LOX/RP-1 wash in emptied band (cutaway has prop tint in pixels).
        try {
            paintEmptyCharcoalOverHull(
                artId, canvas, hullSrc, dest, stage, separated,
                fuelOf(tSec, launch, 1), fuelOf(tSec, launch, 2)
            )
        } catch (t: Throwable) {
            Log.e("LRT99", "empty charcoal over", t)
        }
        try {
            paintArtPathFlames(canvas, cx, baseY, h, tSec, stage, artId, methalox, alpha, launch, hullDest = dest, hullSrc = hullSrc)
        } catch (t: Throwable) {
            Log.e("LRT88", "art-path flames", t)
        }
        try {
            paintPayloadDeploy(canvas, artId, cx, baseY, h, tSec, stage, separated, alpha, launch)
        } catch (t: Throwable) {
            Log.e("LRT95", "payload deploy", t)
        }
        return true
    }

    /**
     * Stamp 90 part assembly API (Darren packs):
     * vehicle_{id}_booster|_s1|_core , _ship|_s2|_upper , _srb
     * Pre-sep: stack. Post-sep: STG1 booster/core only; STG2 Ship/upper only.
     * SRBs omitted after FlightProfiles.srbsGone.
     */
    private data class AssembledFlameParent(
        val dest: RectF,
        val src: Rect
    )

    private fun drawAssembledParts(
        artId: String,
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        methalox: Boolean,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot?
    ): AssembledFlameParent? {
        // Stamp 99: F9 NEVER assembled parts (Chris: STG2 right-chop / tiny). Continuous letterbox only.
        if (artId == "f9") return null
        // Stamp 115: CZ-12 pre-sep MUST be continuous stack (Chris FAIL: tiny upper floating + gap).
        if ((artId == "cz12" || artId == "cz2d" || artId == "kz11" || artId == "cz8a" || artId == "cz6a" || artId == "sr75" || artId == "nuri" || artId == "h3" || artId == "zq3" || artId == "gravity1" || artId == "kinetica1" || artId == "pallas1" || artId == "electron" || artId == "fh") && !separated) return null
        // Prefer shell hulls when Darren ships them; else plain part; else _s1/_s2 aliases.
        val booster = if (artId == "soyuz" || artId == "proton") {
            firstBitmap(
                "vehicle_${artId}_core", "vehicle_${artId}_booster_shell", "vehicle_${artId}_booster",
                "vehicle_${artId}_s1"
            )
        } else {
            firstBitmap(
                "vehicle_${artId}_booster_shell", "vehicle_${artId}_booster",
                "vehicle_${artId}_s1", "vehicle_${artId}_core"
            )
        }
        // tip151: post-sep STG2 uses _s2 first (clean stage band). Pre-sep stack still wants ship/upper nose.
        val upper = if (separated && stage >= 2) {
            firstBitmap(
                "vehicle_${artId}_s2", "vehicle_${artId}_upper",
                "vehicle_${artId}_ship_shell", "vehicle_${artId}_ship"
            )
        } else {
            firstBitmap(
                "vehicle_${artId}_ship_shell", "vehicle_${artId}_ship",
                "vehicle_${artId}_upper", "vehicle_${artId}_s2"
            )
        }
        val srb = firstBitmap("vehicle_${artId}_srb", "vehicle_${artId}_strap")
        val engRing = firstBitmap(
            "vehicle_${artId}_engine_ring",
            "vehicle_${artId}_engine_octaweb",
            "vehicle_${artId}_engine_booster"
        )
        val engShip = firstBitmap(
            "vehicle_${artId}_engine_ship", "vehicle_${artId}_engine_raptors", "vehicle_${artId}_engine_upper"
        )
        if (booster == null && upper == null) return null

        val wantB = if (separated) stage == 1 else true
        val wantU = if (separated) stage >= 2 else true
        val srbGone = FlightProfiles.srbsGone(launch, tSec)
        val wantSrb = artId != "fh" && !srbGone && !separated && srb != null

        val bFrac = if (wantB && wantU && booster != null && upper != null) 0.58f else 1f
        val uFrac = if (wantB && wantU && booster != null && upper != null) 0.42f else 1f
        if ((!wantB || booster == null) && (!wantU || upper == null)) return null

        // Stamp 92 COMPOSITE: engines → tank fills BEHIND → hull ON TOP (cutout windows show fuel).
        // Never draw fills after hull (loose color blocks / bleed outside silhouette).
        var drewStageTanks = false
        var flameDestB: RectF? = null
        var flameDestU: RectF? = null
        var flameSrcB: Rect? = null
        var flameSrcU: Rect? = null
        if (wantB && booster != null) {
            val bH = h * bFrac
            val srcB = partContentSrc("assembled_${artId}_booster", booster)
                ?: Rect(0, 0, booster.width, booster.height)
            val destB = artDestRect(booster, cx, baseY, bH, maxSlotW = h * 0.92f, src = srcB)
            flameDestB = destB
            flameSrcB = srcB
            // Stamp 94: F9 booster/stack already has Merlin side-profile bells — skip octaweb overlay.
            if (engRing != null && artId != "f9") {
                val eH = bH * 0.14f
                drawBitmapSrcInRect(
                    canvas, engRing, null,
                    artDestRect(engRing, cx, baseY + eH * 0.15f, eH, maxSlotW = h * 0.50f),
                    alpha
                )
            }
            // Fills FIRST (behind hull).
            try {
                val lvl = fuelOf(tSec, launch, 1)
                val loxC = Color.argb(240, 60, 190, 255)
                val ch4C = Color.argb(240, 255, 175, 45)
                val ox = firstBitmap(
                    "vehicle_${artId}_tank_s1_ox", "vehicle_${artId}_tank_booster_ox", "vehicle_${artId}_booster_tank_ox"
                )
                val fuel = firstBitmap(
                    "vehicle_${artId}_tank_s1_fuel", "vehicle_${artId}_tank_booster_fuel", "vehicle_${artId}_booster_tank_fuel"
                )
                if (ox != null || fuel != null) {
                    // Stamp 98: dark empty FULL band then colored remaining (97 bbox bands kept).
                    val destH = destB.height().coerceAtLeast(1f)
                    val emptyC = Color.argb(255, 0, 0, 0)
                    if (ox != null) {
                        val n = "vehicle_${artId}_tank_s1_ox"
                        val bb = alphaBBoxCached(n, ox)
                        val mH = ox.height.toFloat().coerceAtLeast(1f)
                        val bt = destB.top + (bb.top / mH) * destH
                        val bb2 = destB.top + (bb.bottom / mH) * destH
                        drawTankMaskLevel(canvas, ox, null, destB, 1f, emptyC, tint = true, bandTop = bt, bandBot = bb2)
                        drawTankMaskLevel(canvas, ox, null, destB, lvl, loxC, tint = true, bandTop = bt, bandBot = bb2)
                    }
                    if (fuel != null) {
                        val n = "vehicle_${artId}_tank_s1_fuel"
                        val bb = alphaBBoxCached(n, fuel)
                        val mH = fuel.height.toFloat().coerceAtLeast(1f)
                        val bt = destB.top + (bb.top / mH) * destH
                        val bb2 = destB.top + (bb.bottom / mH) * destH
                        drawTankMaskLevel(canvas, fuel, null, destB, 1f, emptyC, tint = true, bandTop = bt, bandBot = bb2)
                        drawTankMaskLevel(canvas, fuel, null, destB, lvl, ch4C, tint = true, bandTop = bt, bandBot = bb2)
                    }
                    drewStageTanks = true
                } else {
                    val fills = firstBitmap(
                        "vehicle_${artId}_booster_tank_fills", "vehicle_${artId}_s1_tank_fills"
                    )
                    if (fills != null) {
                        drawTankMaskLevelSplit(canvas, fills, null, destB, lvl, 0, tint = false)
                        drewStageTanks = true
                    }
                }
            } catch (_: Throwable) { }
            // Hull ON TOP — transparent cutouts reveal fills. tip151: content-bbox src.
            drawBitmapSrcInRect(canvas, booster, srcB, destB, alpha)
            // vc161: kill baked LOX/RP-1 wash after assembled hull (same as continuous stamp 99).
            // separated=true → own tanks only (S1 masks on booster dest).
            try {
                paintEmptyCharcoalOverHull(
                    artId, canvas, srcB, destB, 1, true,
                    fuelOf(tSec, launch, 1), fuelOf(tSec, launch, 2)
                )
            } catch (t: Throwable) {
                Log.e("LRT99", "assembled empty-over S1", t)
            }
            val finsBmp = firstBitmap(
                "vehicle_${artId}_grid_fins", "vehicle_${artId}_fins", "vehicle_${artId}_booster_fins"
            )
            if (finsBmp != null) {
                val fH = bH * 0.22f
                val fY = baseY - bH * 0.72f
                drawBitmapSrcInRect(
                    canvas, finsBmp, null,
                    artDestRect(finsBmp, cx, fY + fH, fH, maxSlotW = destB.width() * 1.35f),
                    alpha
                )
            }
            if (wantSrb && srb != null) {
                val four = artId == "soyuz" || artId == "proton"
                val gap = destB.width() * 0.55f
                val sH = bH * 0.72f
                val maxW = h * 0.28f
                if (four) {
                    for (side in listOf(-1f, 1f)) {
                        for (k in listOf(0.55f, 1.08f)) {
                            val x = cx + side * gap * k
                            drawBitmapSrcInRect(
                                canvas, srb, null,
                                artDestRect(srb, x, baseY, sH * (0.92f + 0.08f * k), maxSlotW = maxW * (0.85f + 0.1f * k)),
                                alpha * 0.95f
                            )
                        }
                    }
                } else {
                    drawBitmapSrcInRect(canvas, srb, null, artDestRect(srb, cx - gap, baseY, sH, maxSlotW = maxW), alpha * 0.95f)
                    drawBitmapSrcInRect(canvas, srb, null, artDestRect(srb, cx + gap, baseY, sH, maxSlotW = maxW), alpha * 0.95f)
                }
            }
        }
        if (wantU && upper != null) {
            // tip151: skip empty phantom s2 (sr75) — alias to non-empty upper/ship.
            val upperPair = if (separated && stage >= 2) {
                firstNonEmptyPart(
                    "vehicle_${artId}_s2", "vehicle_${artId}_upper",
                    "vehicle_${artId}_ship_shell", "vehicle_${artId}_ship"
                )
            } else null
            val upperBmp = upperPair?.second ?: upper
            val upperKey = upperPair?.first ?: "assembled_${artId}_upper"
            val uH = h * uFrac
            // Stamp 115: attach flush to actual booster top (artDestRect may shrink H → gap if using h*bFrac).
            val uBase = if (wantB && booster != null) {
                val bH2 = h * bFrac
                val srcB2 = partContentSrc("assembled_${artId}_booster", booster)
                    ?: Rect(0, 0, booster.width, booster.height)
                val destB2 = artDestRect(booster, cx, baseY, bH2, maxSlotW = h * 0.92f, src = srcB2)
                destB2.top + (h * 0.008f) // slight overlap so no hairline gap
            } else baseY
            val srcU = partContentSrc(upperKey, upperBmp)
                ?: Rect(0, 0, upperBmp.width, upperBmp.height)
            val destU = artDestRect(upperBmp, cx, uBase, uH, maxSlotW = h * 0.92f, src = srcU)
            flameDestU = destU
            flameSrcU = srcU
            // Stamp 97: F9 MVac bell baked into ship/upper/s2 hull — skip engShip overlay (no double-bell).
            if (engShip != null && artId != "f9") {
                val eH = uH * 0.16f
                drawBitmapSrcInRect(
                    canvas, engShip, null,
                    artDestRect(engShip, cx, uBase + eH * 0.12f, eH, maxSlotW = h * 0.42f),
                    alpha
                )
            }
            // Fills FIRST (behind ship hull).
            try {
                val lvl = fuelOf(tSec, launch, 2)
                val loxC = Color.argb(240, 60, 190, 255)
                val ch4C = Color.argb(240, 255, 175, 45)
                val ox = firstBitmap(
                    "vehicle_${artId}_tank_s2_ox", "vehicle_${artId}_tank_ship_ox", "vehicle_${artId}_ship_tank_ox"
                )
                val fuel = firstBitmap(
                    "vehicle_${artId}_tank_s2_fuel", "vehicle_${artId}_tank_ship_fuel", "vehicle_${artId}_ship_tank_fuel"
                )
                if (ox != null || fuel != null) {
                    // Stamp 98: dark empty FULL band then colored remaining (97 bbox bands kept).
                    val destH = destU.height().coerceAtLeast(1f)
                    val emptyC = Color.argb(255, 0, 0, 0)
                    if (ox != null) {
                        val n = "vehicle_${artId}_tank_s2_ox"
                        val bb = alphaBBoxCached(n, ox)
                        val mH = ox.height.toFloat().coerceAtLeast(1f)
                        val bt = destU.top + (bb.top / mH) * destH
                        val bb2 = destU.top + (bb.bottom / mH) * destH
                        drawTankMaskLevel(canvas, ox, null, destU, 1f, emptyC, tint = true, bandTop = bt, bandBot = bb2)
                        drawTankMaskLevel(canvas, ox, null, destU, lvl, loxC, tint = true, bandTop = bt, bandBot = bb2)
                    }
                    if (fuel != null) {
                        val n = "vehicle_${artId}_tank_s2_fuel"
                        val bb = alphaBBoxCached(n, fuel)
                        val mH = fuel.height.toFloat().coerceAtLeast(1f)
                        val bt = destU.top + (bb.top / mH) * destH
                        val bb2 = destU.top + (bb.bottom / mH) * destH
                        drawTankMaskLevel(canvas, fuel, null, destU, 1f, emptyC, tint = true, bandTop = bt, bandBot = bb2)
                        drawTankMaskLevel(canvas, fuel, null, destU, lvl, ch4C, tint = true, bandTop = bt, bandBot = bb2)
                    }
                    drewStageTanks = true
                } else {
                    val fills = firstBitmap(
                        "vehicle_${artId}_ship_tank_fills", "vehicle_${artId}_s2_tank_fills"
                    )
                    if (fills != null) {
                        drawTankMaskLevelSplit(canvas, fills, null, destU, lvl, 0, tint = false)
                        drewStageTanks = true
                    }
                }
            } catch (_: Throwable) { }
            // Ship hull ON TOP. tip151: content-bbox src.
            drawBitmapSrcInRect(canvas, upperBmp, srcU, destU, alpha)
            // vc161: kill baked tank colour on upper after sep (Ada stage-fuel DIAGNOSIS).
            // separated=true → own tanks only (S2 masks on upper dest).
            try {
                paintEmptyCharcoalOverHull(
                    artId, canvas, srcU, destU, 2, true,
                    fuelOf(tSec, launch, 1), fuelOf(tSec, launch, 2)
                )
            } catch (t: Throwable) {
                Log.e("LRT99", "assembled empty-over S2", t)
            }
        }
        // Fallback masks only when assembly drew no stage fills — still behind nothing here,
        // so skip if we already composited fills under hull (avoids on-top bleed).
        if (!drewStageTanks) {
            val envelope = RectF(cx - h * 0.22f, baseY - h, cx + h * 0.22f, baseY)
            try {
                drawStageTankMasks(
                    artId, canvas, null, envelope, stage, separated,
                    fuelOf(tSec, launch, 1), fuelOf(tSec, launch, 2), methalox,
                    (alpha * 0.35f).coerceIn(0.15f, 0.45f)
                )
            } catch (_: Throwable) { }
        }
        // Stamp 95: payload/fairing deploy motion from existing pieces + f9_dep timing.
        try {
            paintPayloadDeploy(canvas, artId, cx, baseY, h, tSec, stage, separated, alpha, launch)
        } catch (t: Throwable) {
            Log.e("LRT95", "payload deploy", t)
        }
        // tip151: AssembledFlameParent hullSrc = content bbox (was full canvas → plume mid-body).
        val parent = when {
            stage >= 2 && flameDestU != null && flameSrcU != null ->
                AssembledFlameParent(flameDestU, flameSrcU)
            flameDestB != null && flameSrcB != null ->
                AssembledFlameParent(flameDestB, flameSrcB)
            flameDestU != null && flameSrcU != null ->
                AssembledFlameParent(flameDestU, flameSrcU)
            else -> null
        }
        return parent
    }

    private fun firstBitmap(vararg names: String): Bitmap? {
        for (n in names) loadVehicleDrawable(n)?.let { return it }
        return null
    }

    /** tip151: content alpha-bbox for assembled part dest/hullSrc. Empty plate → null (sr75 phantom s2). */
    private fun partContentSrc(cacheKey: String, bmp: Bitmap): Rect? {
        val bb = alphaBBoxCached(cacheKey, bmp)
        if (bb.width() <= 2 || bb.height() <= 2) return null
        return bb
    }

    /**
     * tip151: STG2/upper bitmap with empty opaque plate (sr75 sentinel) falls through to ship/upper.
     * Soft-FAIL claim phantom published S2 — alias only.
     */
    private fun firstNonEmptyPart(vararg names: String): Pair<String, Bitmap>? {
        for (n in names) {
            val bmp = loadVehicleDrawable(n) ?: continue
            val bb = alphaBBoxCached(n, bmp)
            if (bb.width() > 2 && bb.height() > 2) return n to bmp
        }
        return null
    }

    /**
     * Stamp 95: simple deploy motion using EXISTING fairing/payload drawables.
     * Keyed off FlightProfiles tape PAYLOAD DEPLOYMENT (f9_dep etc). No fantasy ships.
     */
    private fun paintPayloadDeploy(
        canvas: Canvas,
        artId: String,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        alpha: Float,
        launch: LaunchSnapshot?
    ) {
        if (!separated || stage < 2) return
        val deploy = FlightProfiles.events(launch).firstOrNull { e ->
            val t = e.second.uppercase()
            "APPROACHING" !in t && (
                "PAYLOAD DEPLOYMENT" in t ||
                    (("DEPLOY" in t) && ("LEGS" !in t) && ("DOOR" !in t) && ("GRID" !in t))
            )
        }?.first ?: return
        val fairing = firstBitmap("vehicle_${artId}_fairing")
        val payload = firstBitmap("vehicle_${artId}_payload")
        if (fairing == null && payload == null) return
        val window = 90f
        if (tSec < deploy - 8f || tSec > deploy + window) return
        val u = when {
            tSec < deploy -> 0f
            else -> ((tSec - deploy) / window).coerceIn(0f, 1f)
        }
        val noseBase = baseY - h * 0.78f
        val pieceH = h * 0.20f
        if (fairing != null) {
            val split = u * h * 0.16f
            val drop = u * h * 0.10f
            val a = (alpha * (1f - u * 0.65f)).coerceIn(0.15f, 1f)
            drawBitmapSrcInRect(
                canvas, fairing, null,
                artDestRect(fairing, cx - split, noseBase + drop + pieceH, pieceH, maxSlotW = h * 0.18f),
                a
            )
            drawBitmapSrcInRect(
                canvas, fairing, null,
                artDestRect(fairing, cx + split, noseBase + drop + pieceH, pieceH, maxSlotW = h * 0.18f),
                a
            )
        }
        if (payload != null && tSec >= deploy) {
            val drift = u * h * 0.32f
            val a = (alpha * (1f - u * 0.45f)).coerceIn(0.20f, 1f)
            drawBitmapSrcInRect(
                canvas, payload, null,
                artDestRect(payload, cx, noseBase - drift + pieceH * 0.55f, pieceH * 0.65f, maxSlotW = h * 0.12f),
                a
            )
        }
    }

    /** HW-safe plume when enginesLit > 0. Stamp 99 ELON: never squash full-frame flame into fh stub. */
    private fun paintArtPathFlames(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        artId: String,
        methalox: Boolean,
        alpha: Float,
        launch: LaunchSnapshot?,
        hullDest: RectF? = null,
        hullSrc: Rect? = null
    ) {
        val sep = FlightProfiles.sepTime(launch)
        if (!burning(tSec, launch, stage, sep)) return
        val flameName = if (stage >= 2) {
            arrayOf(
                "vehicle_${artId}_flame_s2",
                "vehicle_${artId}_flame_ship",
                "vehicle_${artId}_exhaust_ship"
            )
        } else {
            arrayOf(
                "vehicle_${artId}_flame_s1",
                "vehicle_${artId}_flame_booster",
                "vehicle_${artId}_exhaust_booster"
            )
        }
        val bmp = firstBitmap(*flameName) 
        if (bmp != null) {
            val flick = 0.82f + 0.18f * sin((tSec * 33f + cx * 0.07f).toDouble()).toFloat()
            val fName = flameName.firstOrNull { loadVehicleDrawable(it) != null } ?: flameName[0]
            val fbb = alphaBBoxCached(fName, bmp)
            val hull = hullDest
            if (hull != null && hullSrc != null && hullSrc.height() > 0) {
                // Stamp 100: continuous hullSrc→dest map so plume top == bell exit (zero gap).
                // Same scale as hull content-bbox fill; Darren LARGE Vac width kept.
                val scaleY = hull.height() / hullSrc.height().toFloat()
                val scaleX = hull.width() / hullSrc.width().toFloat()
                val naturalW = fbb.width() * scaleX
                val naturalH = fbb.height() * scaleY
                val fw = if (stage >= 2) {
                    (naturalW * 1.55f).coerceAtLeast(hull.width() * 1.15f)
                } else {
                    (naturalW * 1.35f).coerceAtLeast(hull.width() * 0.85f)
                }
                val fh = (naturalH * (if (stage >= 2) 1.35f else 1.25f) * flick)
                    .coerceAtLeast(hull.height() * (if (stage >= 2) 0.18f else 0.10f))
                // Map flame content top through hullSrc; clamp so STG2 sits flush under MVac exit.
                val mappedTop = hull.top + (fbb.top - hullSrc.top) * scaleY
                val plumeTop = if (stage >= 2) {
                    // Flush under MVac: prefer mapped top, never below hull.bottom (gap FAIL).
                    mappedTop.coerceAtMost(hull.bottom)
                } else {
                    // S1 lock: content under hull bottom (octaweb ~y0.90).
                    min(mappedTop, hull.bottom - hull.height() * 0.02f)
                }
                val dest = RectF(cx - fw * 0.5f, plumeTop, cx + fw * 0.5f, plumeTop + fh)
                drawBitmapSrcInRect(canvas, bmp, fbb, dest, (alpha * flick).coerceIn(0.70f, 1f))
            } else if (hull != null) {
                // Same dest as hull (full-frame aligned); extend slightly below for exhaust past baseY.
                val extend = if (stage >= 2) hull.height() * 0.08f else hull.height() * 0.16f
                val dest = RectF(hull.left, hull.top, hull.right, hull.bottom + extend * flick)
                drawBitmapSrcInRect(canvas, bmp, null, dest, (alpha * flick).coerceIn(0.70f, 1f))
            } else {
                // Fallback: content flame sprite under baseY — still use flame bbox, not full 1200.
                val fw = if (stage >= 2) h * 0.22f else h * 0.40f
                val fh = if (stage >= 2) h * 0.28f else h * 0.22f
                val dest = RectF(cx - fw * 0.5f, baseY - fh * 0.05f, cx + fw * 0.5f, baseY + fh * flick)
                drawBitmapSrcInRect(canvas, bmp, fbb, dest, (alpha * flick).coerceIn(0.70f, 1f))
            }
            // Stamp 102 hardwire: China/SRB flame_* may bake side plumes only.
            // Lit core => center plume. Never double-stack on F9/FH (stamp 101 lock).
            if (stage <= 1 && artId != "f9" && artId != "fh") {
                val tot = VehicleCatalog.spec(launch).s1Engines
                val litN = FlightProfiles.enginesLit(tSec, launch, 1, tot)
                if (litN > 0) {
                    val kindCore = when {
                        artId == "starship" || artId == "zq3" || methalox || artId == "glenn" || artId == "vulcan" -> "raptor"
                        artId == "sls" -> "rs25"
                        artId == "soyuz" || artId == "proton" -> "rd107"
                        else -> "merlin"
                    }
                    val plumeY = hullDest?.bottom ?: baseY
                    flame(canvas, cx, plumeY, h * 0.22f, h * 0.28f, alpha, tSec, kindCore)
                }
            }
            return
        }
        val kind = when {
            artId == "starship" || methalox || artId == "glenn" || artId == "vulcan" -> "raptor"
            artId == "sls" -> "rs25"
            artId == "soyuz" || artId == "proton" -> "rd107"
            artId.contains("lm") || artId == "cz8a" || artId == "cz6a" || artId == "nuri" || artId == "sr75" || artId == "h3" || artId == "cz12" || artId == "cz2d" || artId == "kz11" || artId == "gravity1" || artId == "kinetica1" || artId == "pallas1" || artId == "electron" || artId == "fh" -> "merlin"
            else -> "merlin"
        }
        val fw = if (stage >= 2) h * 0.16f else h * 0.30f
        val fh = if (stage >= 2) h * 0.20f else h * 0.34f
        flame(canvas, cx, baseY, fw, fh, alpha, tSec, kind)
    }

    private fun artDestRect(
        bmp: Bitmap,
        cx: Float,
        baseY: Float,
        h: Float,
        maxSlotW: Float = Float.MAX_VALUE,
        src: Rect? = null
    ): RectF {
        // Stamp 99: aspect from SRC crop when present (stage letterbox). Cap width → shrink H (never chop right).
        val srcW = (src?.width() ?: bmp.width).toFloat().coerceAtLeast(1f)
        val srcH = (src?.height() ?: bmp.height).toFloat().coerceAtLeast(1f)
        var destH = h.coerceAtLeast(8f)
        var destW = destH * (srcW / srcH)
        val cap = maxSlotW.coerceAtLeast(8f)
        if (destW > cap) {
            destW = cap
            destH = destW * (srcH / srcW)
        }
        val left = cx - destW / 2f
        return RectF(left, baseY - destH, left + destW, baseY)
    }

    fun fitHeightForSlot(slotW: Float, slotH: Float, aspectWH: Float = 0.20f): Float {
        // Stamp 99 ELON: content aspect ~0.10–0.29 (NOT 0.40 padded frame). Fill slot; letterbox > chop.
        val maxH = slotH.coerceAtLeast(8f) * 1.00f
        val maxW = slotW.coerceAtLeast(8f) * 0.96f
        val hFromW = maxW / aspectWH.coerceIn(0.08f, 0.55f)
        return min(maxH, hFromW)
    }

    /**
     * Stamp 100 soft: CONTENT alpha-bbox src. STACK full; STG1 booster-only Y-band;
     * STG2 upper-only ending at MVac exit (no botPad into booster cyan/structure).
     * Letterbox > chop. Do not regress stamp 99 content-fill / BLACK empty / S1 flame lock.
     */
    private fun stageHullSrcRect(artId: String, hull: Bitmap, stage: Int, separated: Boolean): Rect {
        val stackBb = alphaBBoxCached("vehicle_${artId}_stack_content", hull)
        val s2Part = firstBitmap(
            "vehicle_${artId}_s2", "vehicle_${artId}_ship", "vehicle_${artId}_upper"
        )
        val s1Part = firstBitmap(
            "vehicle_${artId}_s1", "vehicle_${artId}_booster", "vehicle_${artId}_core"
        )
        val s2Bb = if (s2Part != null && s2Part.width == hull.width && s2Part.height == hull.height) {
            alphaBBoxCached("vehicle_${artId}_s2", s2Part)
        } else null
        val s1Bb = if (s1Part != null && s1Part.width == hull.width && s1Part.height == hull.height) {
            alphaBBoxCached("vehicle_${artId}_s1", s1Part)
        } else null

        val bb: Rect = if (!separated) {
            // Pre-sep FULL STACK continuous content.
            stackBb
        } else if (stage >= 2) {
            // Upper-only (ship/upper/s2). Bottom = MVac exit — never extend into S1.
            s2Bb ?: Rect(
                stackBb.left,
                stackBb.top,
                stackBb.right,
                (stackBb.top + (stackBb.height() * 0.36f).toInt()).coerceAtMost(stackBb.bottom)
            )
        } else {
            // Booster-only: cut at S2/MVac exit. s1/booster alpha top still has MVac glued — reject it.
            // Interstage sliver OK above cut. Fairing/S2/MVac must NOT appear on STG1 plate.
            val cut = (s2Bb?.bottom ?: (s1Bb?.top ?: (stackBb.top + (stackBb.height() * 0.30f).toInt())))
            val inter = max(2, ((s1Bb?.height() ?: stackBb.height()) * 0.012f).toInt())
            val top = (cut - inter).coerceAtLeast(stackBb.top)
            val bot = (s1Bb?.bottom ?: stackBb.bottom).coerceAtMost(hull.height)
            Rect(
                (s1Bb?.left ?: stackBb.left),
                top,
                (s1Bb?.right ?: stackBb.right),
                bot.coerceAtLeast(top + 1)
            )
        }

        // stamp 101 clean bell — no pad wings around MVac.
        val padX = if (separated && stage >= 2) {
            max(2, (bb.width() * 0.02f).toInt())
        } else {
            max(2, (bb.width() * 0.10f).toInt())
        }
        val padY = max(2, (bb.height() * 0.03f).toInt())
        val left = (bb.left - padX).coerceAtLeast(0)
        // STG1: never pad upward past S2/MVac cut (would re-glue upperstage).
        val top = if (separated && stage == 1) {
            bb.top.coerceAtLeast(0)
        } else {
            (bb.top - padY).coerceAtLeast(0)
        }
        val right = (bb.right + padX).coerceAtMost(hull.width)
        // STG2: bot = MVac exit exactly (no pad into booster). STG1/STACK: modest padY.
        val bot = if (separated && stage >= 2) {
            bb.bottom.coerceAtMost(hull.height)
        } else {
            (bb.bottom + padY).coerceAtMost(hull.height)
        }
        return Rect(left, top, right.coerceAtLeast(left + 1), bot.coerceAtLeast(top + 1))
    }

    private fun drawBitmapSrcInRect(canvas: Canvas, bmp: Bitmap, src: Rect?, dest: RectF, alpha: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.alpha = (255f * alpha.coerceIn(0.15f, 1f)).toInt().coerceIn(0, 255)
        }
        canvas.drawBitmap(bmp, src, dest, paint)
    }

    private fun drawBitmapInRect(canvas: Canvas, bmp: Bitmap, dest: RectF, alpha: Float) {
        drawBitmapSrcInRect(canvas, bmp, null, dest, alpha)
    }

    private fun vehicleHullBitmap(artId: String): Bitmap? {
        // Stamp 97: prefer cutaway-readable hulls; opaque shell LAST.
        val names = arrayOf(
            "vehicle_${artId}_stack",
            "vehicle_${artId}_cutaway",
            "vehicle_${artId}_side",
            "vehicle_$artId",
            "vehicle_${artId}_shell",
            "vehicle_${artId}_fuel"
        )
        for (name in names) {
            loadVehicleDrawable(name)?.let { return it }
        }
        return null
    }

    /** Stamp 97: scan mask alpha once; cache bbox. Never call on hot path repeatedly. */
    private fun alphaBBoxCached(name: String, mask: Bitmap): Rect {
        maskAlphaBBox[name]?.let { return it }
        val w = mask.width.coerceAtLeast(1)
        val h = mask.height.coerceAtLeast(1)
        val pixels = IntArray(w * h)
        mask.getPixels(pixels, 0, w, 0, 0, w, h)
        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        var i = 0
        while (i < pixels.size) {
            if ((pixels[i] ushr 24) > 8) {
                val x = i % w
                val y = i / w
                if (x < minX) minX = x
                if (y < minY) minY = y
                if (x > maxX) maxX = x
                if (y > maxY) maxY = y
            }
            i++
        }
        val box = if (maxX < 0) Rect(0, 0, w, h) else Rect(minX, minY, maxX + 1, maxY + 1)
        maskAlphaBBox[name] = box
        return box
    }

    /**
     * Stamp 99 ELON: AFTER hull — overpaint emptied band opaque BLACK.
     * Charcoal-behind alone CANNOT clear baked cyan/orange in cutaway/stack windows.
     * Remaining band: re-tint LOX/RP-1 on top at alpha 255 so fill line screams.
     */
    private fun paintEmptyCharcoalOverHull(
        artId: String,
        canvas: Canvas,
        hullSrc: Rect?,
        dest: RectF,
        stage: Int,
        separated: Boolean,
        fuel1: Float,
        fuel2: Float
    ) {
        val black = Color.argb(255, 0, 0, 0)
        val lox = Color.argb(255, 60, 190, 255)
        val rp1 = Color.argb(255, 255, 130, 40)
        val (drawS1, drawS2) = AssembledEmptyOver.emptyOverMaskStages(stage, separated)
        data class Layer(val suffix: String, val level: Float, val prop: Int)
        val layers = mutableListOf<Layer>()
        if (drawS1) {
            layers += Layer("tank_s1_ox", fuel1, lox)
            layers += Layer("tank_s1_fuel", fuel1, rp1)
        }
        if (drawS2) {
            layers += Layer("tank_s2_ox", fuel2, lox)
            layers += Layer("tank_s2_fuel", fuel2, rp1)
        }
        val destH = dest.height().coerceAtLeast(1f)
        for (layer in layers) {
            val name = "vehicle_${artId}_${layer.suffix}"
            val mask = loadVehicleDrawable(name) ?: continue
            val bbox = alphaBBoxCached(name, mask)
            val srcTop = (hullSrc?.top ?: 0).toFloat()
            val srcH = (hullSrc?.height() ?: mask.height).toFloat().coerceAtLeast(1f)
            val bTop = dest.top + (bbox.top - srcTop) / srcH * destH
            val bBot = dest.top + (bbox.bottom - srcTop) / srcH * destH
            val lvl = layer.level.coerceIn(0f, 1f)
            // Stamp 100: STG2 tanks/empty stop ABOVE MVac bell (no cyan rect under bell).
            val bellCeil = if (separated && stage >= 2) {
                dest.top + destH * 0.78f
            } else dest.bottom
            val top = bTop.coerceAtMost(bBot)
            val bot = bBot.coerceAtLeast(top + 1f).coerceAtMost(bellCeil)
            if (bot <= top + 0.5f) continue
            val bandH = (bot - top).coerceAtLeast(1f)
            val fillTop = bot - bandH * lvl
            // Emptied region [top, fillTop] → pure BLACK over hull (kills baked prop tint).
            if (fillTop > top + 0.5f) {
                val saved = canvas.save()
                canvas.clipRect(dest.left, top.coerceIn(dest.top, dest.bottom), dest.right, fillTop.coerceIn(dest.top, dest.bottom))
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    colorFilter = PorterDuffColorFilter(black, PorterDuff.Mode.SRC_IN)
                    alpha = 255
                }
                val mSrc = if (hullSrc != null) {
                    val ll = hullSrc.left.coerceIn(0, (mask.width - 1).coerceAtLeast(0))
                    val tt = hullSrc.top.coerceIn(0, (mask.height - 1).coerceAtLeast(0))
                    val rr = hullSrc.right.coerceIn(ll + 1, mask.width.coerceAtLeast(ll + 1))
                    val bb = hullSrc.bottom.coerceIn(tt + 1, mask.height.coerceAtLeast(tt + 1))
                    Rect(ll, tt, rr, bb)
                } else {
                    Rect(0, 0, mask.width, mask.height)
                }
                canvas.drawBitmap(mask, mSrc, dest, p)
                canvas.restoreToCount(saved)
            }
            // Remaining propellant on TOP at full alpha so fill line reads on phone.
            if (lvl > 0.001f) {
                drawTankMaskLevel(canvas, mask, hullSrc, dest, lvl, layer.prop, tint = true, bandTop = top, bandBot = bot)
            }
        }
    }

    private fun drawStageTankMasks(
        artId: String,
        canvas: Canvas,
        hullSrc: Rect?,
        dest: RectF,
        stage: Int,
        separated: Boolean,
        fuel1: Float,
        fuel2: Float,
        methalox: Boolean,
        alpha: Float
    ): Boolean {
        // Stamp 99 ELON: fills-behind still; emptied band later BLACK-over-hull (baked tanks).
        // Keep 97 fills-behind + alpha bbox bands — no geometry thrash.
        val a = 255
        val empty = Color.argb(255, 0, 0, 0)
        val lox = Color.argb(a, 60, 190, 255)
        val fuelC = if (methalox)
            Color.argb(a, 255, 175, 45)
        else
            Color.argb(a, 255, 130, 40)
        val drawS1 = stage == 1
        val drawS2 = stage == 2 || (stage == 1 && !separated)
        val layers = mutableListOf<Triple<String, Float, Int>>()
        if (drawS1) {
            layers += Triple("tank_s1_ox", fuel1, lox)
            layers += Triple("tank_s1_fuel", fuel1, fuelC)
        }
        if (drawS2) {
            layers += Triple("tank_s2_ox", fuel2, lox)
            layers += Triple("tank_s2_fuel", fuel2, fuelC)
        }
        var any = false
        val destH = dest.height().coerceAtLeast(1f)
        for ((suffix, level, color) in layers) {
            val name = "vehicle_${artId}_$suffix"
            val mask = loadVehicleDrawable(name) ?: continue
            any = true
            // Stamp 99: map mask bbox into dest in HULL SRC space (content crop), not full 1200.
            // Do NOT mid-split dest — that clips real islands (esp. S2 fuel) to ZERO.
            val bbox = alphaBBoxCached(name, mask)
            val srcTop = (hullSrc?.top ?: 0).toFloat()
            val srcH = (hullSrc?.height() ?: mask.height).toFloat().coerceAtLeast(1f)
            val bTop = dest.top + (bbox.top - srcTop) / srcH * destH
            var bBot = dest.top + (bbox.bottom - srcTop) / srcH * destH
            // Stamp 100: STG2 — exclude lower ~bell fraction (no LOX/tank under MVac).
            if (separated && stage >= 2) {
                val bellCeil = dest.top + destH * 0.78f
                bBot = bBot.coerceAtMost(bellCeil)
                if (bBot <= bTop + 0.5f) continue
            }
            // Dark empty FULL band, then colored remaining level only (emptied stays dark).
            drawTankMaskLevel(canvas, mask, hullSrc, dest, 1f, empty, bandTop = bTop, bandBot = bBot)
            drawTankMaskLevel(canvas, mask, hullSrc, dest, level, color, bandTop = bTop, bandBot = bBot)
        }
        return any
    }

    /**
     * Stamp 97: deplete within [bandTop, bandBot] at SAME lvl (lockstep ox+fuel per stage).
     * For full-canvas discrete tank_* masks, bands come from alpha bbox — not dest mid-split.
     */
    private fun drawTankMaskLevel(
        canvas: Canvas,
        mask: Bitmap,
        hullSrc: Rect?,
        dest: RectF,
        level: Float,
        color: Int,
        tint: Boolean = true,
        bandTop: Float = dest.top,
        bandBot: Float = dest.bottom
    ) {
        val lvl = level.coerceIn(0f, 1f)
        if (lvl <= 0.001f) return
        val mSrc = if (hullSrc != null) {
            val l = hullSrc.left.coerceIn(0, (mask.width - 1).coerceAtLeast(0))
            val t = hullSrc.top.coerceIn(0, (mask.height - 1).coerceAtLeast(0))
            val r = hullSrc.right.coerceIn(l + 1, mask.width.coerceAtLeast(l + 1))
            val b = hullSrc.bottom.coerceIn(t + 1, mask.height.coerceAtLeast(t + 1))
            Rect(l, t, r, b)
        } else {
            Rect(0, 0, mask.width, mask.height)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            if (tint && color != 0) {
                colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)
            }
            this.alpha = 255
        }
        val top = bandTop.coerceAtMost(bandBot)
        val bot = bandBot.coerceAtLeast(top + 1f)
        val bandH = (bot - top).coerceAtLeast(1f)
        val fillTop = bot - bandH * lvl
        val saved = canvas.save()
        canvas.clipRect(
            dest.left,
            fillTop.coerceIn(dest.top, dest.bottom),
            dest.right,
            bot.coerceIn(dest.top, dest.bottom)
        )
        canvas.drawBitmap(mask, mSrc, dest, paint)
        canvas.restoreToCount(saved)
    }

    /** Combined *_tank_fills: split dest height 50/50, same lvl both halves. */
    private fun drawTankMaskLevelSplit(
        canvas: Canvas,
        mask: Bitmap,
        hullSrc: Rect?,
        dest: RectF,
        level: Float,
        color: Int,
        tint: Boolean = true
    ) {
        val mid = (dest.top + dest.bottom) * 0.5f
        drawTankMaskLevel(canvas, mask, hullSrc, dest, level, color, tint, bandTop = dest.top, bandBot = mid)
        drawTankMaskLevel(canvas, mask, hullSrc, dest, level, color, tint, bandTop = mid, bandBot = dest.bottom)
    }


    private fun loadVehicleDrawable(name: String): Bitmap? {
        if (name in artTried) return artCache[name]
        artTried += name
        val res = hostResources ?: run {
            artCache[name] = null
            return null
        }
        val pkg = hostPackage ?: run {
            artCache[name] = null
            return null
        }
        val id = res.getIdentifier(name, "drawable", pkg)
        if (id == 0) {
            artCache[name] = null
            return null
        }
        val bmp = BitmapFactory.decodeResource(res, id)
        artCache[name] = bmp
        return bmp
    }

    // Kept for hull-clipped geometric fallback only.
    private fun overlayLmTanks(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        wide: Boolean,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot?
    ) {
        val drawS1 = stage == 1
        val drawS2 = stage == 2 || (stage == 1 && !separated)
        val coreW = h * if (wide) 0.10f else 0.07f
        val s1H = if (drawS2 && drawS1) h * 0.56f else if (drawS1) h * 0.92f else 0f
        if (drawS1) {
            tanks(canvas, cx, baseY - s1H, baseY, coreW, fuelOf(tSec, launch, 1), false, lamp, alpha)
            if (!separated) {
                val nBoost = if (wide) 4 else 2
                for (i in 0 until nBoost) {
                    val side = if (i < nBoost / 2) -1f else 1f
                    val k = if (nBoost == 4) (0.55f + (i % 2) * 0.55f) else 1.05f
                    val x = cx + side * coreW * (1.15f + k * 0.15f)
                    val bw = coreW * 0.38f
                    tanks(canvas, x, baseY - s1H * 0.78f, baseY, bw, fuelOf(tSec, launch, 1), false, lamp, alpha)
                }
            }
        }
        if (drawS2) {
            val bot = if (drawS1) baseY - s1H else baseY
            val s2H = if (drawS1) h * 0.24f else h * 0.55f
            tanks(canvas, cx, bot - s2H, bot, coreW * 0.72f, fuelOf(tSec, launch, 2), false, lamp, alpha)
        }
    }

    private fun overlayCoreTanks(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        methalox: Boolean,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot?,
        cores: Int
    ) {
        val drawS1 = stage == 1
        val drawS2 = stage == 2 || (stage == 1 && !separated)
        val coreW = h * 0.085f
        val s1H = if (drawS2 && drawS1) h * 0.58f else if (drawS1) h * 0.90f else 0f
        if (drawS1) {
            val n = cores.coerceIn(1, 3)
            for (i in 0 until n) {
                val x = when {
                    n == 1 -> cx
                    n == 2 -> cx + (if (i == 0) -1f else 1f) * coreW * 1.35f
                    else -> cx + (i - 1) * coreW * 1.55f
                }
                tanks(canvas, x, baseY - s1H, baseY, coreW, fuelOf(tSec, launch, 1), methalox, lamp, alpha)
            }
        }
        if (drawS2) {
            val bot = if (drawS1) baseY - s1H else baseY
            val s2H = if (drawS1) h * 0.26f else h * 0.55f
            tanks(canvas, cx, bot - s2H, bot, coreW * 0.72f, fuelOf(tSec, launch, 2), methalox, lamp, alpha)
        }
    }

    /** Stamp 90: soft body when packs/art missing — NOT blocky geometric twins. */
    private fun cleanSilhouette(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        stage: Int,
        separated: Boolean,
        skin: TelemetrySkin.Tokens,
        lamp: Float,
        alpha: Float
    ) {
        val body = lampAlpha(Color.parseColor("#C8D0D8"), lamp, alpha * 0.92f)
        val edge = lampAlpha(skin.accent, lamp, alpha * 0.55f)
        val w = h * 0.16f
        val top = baseY - h
        fill.color = body
        canvas.drawRoundRect(cx - w, top + h * 0.06f, cx + w, baseY, w * 0.45f, w * 0.45f, fill)
        path.reset()
        path.moveTo(cx, top)
        path.lineTo(cx - w * 0.85f, top + h * 0.10f)
        path.lineTo(cx + w * 0.85f, top + h * 0.10f)
        path.close()
        canvas.drawPath(path, fill)
        stroke.color = edge
        stroke.strokeWidth = max(1.2f, h * 0.012f)
        canvas.drawRoundRect(cx - w, top + h * 0.06f, cx + w, baseY, w * 0.45f, w * 0.45f, stroke)
        if (separated && stage >= 2) {
            canvas.drawLine(cx - w * 1.15f, baseY - h * 0.35f, cx - w, baseY - h * 0.15f, stroke)
            canvas.drawLine(cx + w * 1.15f, baseY - h * 0.35f, cx + w, baseY - h * 0.15f, stroke)
        }
    }

    fun bookGap(
        canvas: Canvas,
        cx: Float,
        y: Float,
        h: Float,
        skin: TelemetrySkin.Tokens,
        lamp: Float
    ) {
        fill.shader = null
        fill.color = Color.argb(190, 12, 10, 4)
        val w = h * 1.15f
        canvas.drawRoundRect(cx - w, y - h * 0.22f, cx + w, y + h * 0.28f, 8f, 8f, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 2.4f
        stroke.color = lampAlpha(skin.hold, lamp, 1f)
        canvas.drawRoundRect(cx - w, y - h * 0.22f, cx + w, y + h * 0.28f, 8f, 8f, stroke)
        stroke.style = Paint.Style.FILL
        stroke.color = lampAlpha(skin.hold, lamp, 1f)
        stroke.strokeWidth = 0f
        fill.color = lampAlpha(skin.hold, lamp, 1f)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lampAlpha(skin.hold, lamp, 1f)
            textAlign = Paint.Align.CENTER
            textSize = (h * 0.10f).coerceIn(9f, 16f)
            isFakeBoldText = false
        }
        canvas.drawText(VehicleCatalog.UPDATE_HEAD, cx, y - h * 0.02f, textPaint)
        textPaint.color = lampAlpha(skin.text, lamp, 1f)
        textPaint.textSize = (h * 0.08f).coerceIn(8f, 13f)
        canvas.drawText("WILL NOT INVENT DRAWING OR NUMBERS", cx, y + h * 0.16f, textPaint)
    }

    /**
     * Tangent ogive. Single peak. Not a circle, not dual-quad.
     * [base] is the cylinder join (larger y), [tip] is the nose (smaller y).
     */
    fun ogive(
        canvas: Canvas,
        cx: Float,
        base: Float,
        tip: Float,
        halfW: Float,
        fillC: Int,
        strokeC: Int
    ) {
        // ONE nose for the whole catalog. Canvas y grows down.
        // join = engines side (larger y). nose = pointy end UP (smaller y).
        val join = maxOf(base, tip)
        val noseY = minOf(base, tip)
        val L = (join - noseY).coerceAtLeast(1.5f)
        val R = halfW.coerceAtLeast(0.8f)
        val rho = (R * R + L * L) / (2f * R)
        path.reset()
        val steps = 14
        // i=0 at the point (top). i=steps at the cylinder join (full width).
        for (i in 0..steps) {
            val fromNose = L * i / steps
            val yr = (sqrt(max(0f, rho * rho - (L - fromNose) * (L - fromNose))) + R - rho).coerceAtLeast(0f)
            val y = noseY + fromNose
            if (i == 0) path.moveTo(cx - yr, y) else path.lineTo(cx - yr, y)
        }
        for (i in steps downTo 0) {
            val fromNose = L * i / steps
            val yr = (sqrt(max(0f, rho * rho - (L - fromNose) * (L - fromNose))) + R - rho).coerceAtLeast(0f)
            path.lineTo(cx + yr, noseY + fromNose)
        }
        path.close()
        fill.shader = null
        fill.color = fillC
        canvas.drawPath(path, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 1.6f
        stroke.color = strokeC
        canvas.drawPath(path, stroke)
    }

    /** Shuttle/SLS five-segment SRB: cylinder + frustum + blunt ogive. Not a needle. */
    fun srbFrustumOgive(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        topY: Float,
        halfW: Float,
        fillC: Int,
        strokeC: Int
    ) {
        val bodyH = (baseY - topY).coerceAtLeast(8f)
        val frustumH = bodyH * 0.10f
        val ogiveH = bodyH * 0.08f
        val cylTop = topY + frustumH + ogiveH
        val frustTop = topY + ogiveH
        val tipR = halfW * 0.70f
        fill.shader = null
        fill.color = fillC
        canvas.drawRoundRect(cx - halfW, cylTop, cx + halfW, baseY, 3f, 3f, fill)
        path.reset()
        path.moveTo(cx - halfW, cylTop)
        path.lineTo(cx - tipR, frustTop)
        path.lineTo(cx + tipR, frustTop)
        path.lineTo(cx + halfW, cylTop)
        path.close()
        canvas.drawPath(path, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 1.5f
        stroke.color = strokeC
        canvas.drawRoundRect(cx - halfW, cylTop, cx + halfW, baseY, 3f, 3f, stroke)
        canvas.drawPath(path, stroke)
        ogive(canvas, cx, frustTop, topY, tipR, fillC, strokeC)
    }

    private fun tanks(
        canvas: Canvas,
        x: Float,
        top: Float,
        bot: Float,
        halfW: Float,
        fuel: Float,
        methalox: Boolean,
        lamp: Float,
        alpha: Float
    ) {
        if (bot - top < 6f || halfW < 2.2f) return
        val rim = (halfW * 0.08f).coerceAtLeast(1.1f)
        val innerL = x - halfW + rim
        val innerR = x + halfW - rim
        val pad = ((bot - top) * 0.028f).coerceAtLeast(1.4f)
        val tankTop = top + pad
        val tankBot = bot - pad
        val bulk = tankTop + (tankBot - tankTop) * 0.52f
        fill.shader = null
        fill.color = Color.argb((240 * alpha).toInt().coerceIn(0, 255), 8, 10, 14)
        canvas.drawRect(innerL, tankTop, innerR, tankBot, fill)
        val lox = Color.argb((255 * alpha).toInt().coerceIn(0, 255), 60, 190, 255)
        val fuelC = if (methalox)
            Color.argb((255 * alpha).toInt().coerceIn(0, 255), 255, 175, 45)
        else
            Color.argb((255 * alpha).toInt().coerceIn(0, 255), 255, 130, 40)
        val f = fuel.coerceIn(0f, 1f)
        if (f > 0f) {
            fill.color = lox
            canvas.drawRect(innerL, bulk - (bulk - tankTop) * f, innerR, bulk, fill)
            fill.color = fuelC
            canvas.drawRect(innerL, tankBot - (tankBot - bulk) * f, innerR, tankBot, fill)
        }
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 1.4f
        stroke.color = Color.argb((210 * alpha).toInt().coerceIn(0, 255), 210, 225, 240)
        canvas.drawLine(innerL, bulk, innerR, bulk, stroke)
    }

    private fun bell(
        canvas: Canvas,
        cx: Float,
        y: Float,
        halfW: Float,
        hBell: Float,
        lamp: Float,
        alpha: Float,
        copper: Boolean
    ) {
        if (halfW < 1.4f || hBell < 2f) return
        val throat = halfW * 0.40f
        path.reset()
        path.moveTo(cx - throat, y)
        path.lineTo(cx + throat, y)
        path.lineTo(cx + halfW, y + hBell)
        path.lineTo(cx - halfW, y + hBell)
        path.close()
        fill.shader = null
        fill.color = lampAlpha(
            if (copper) Color.parseColor("#C46A28") else Color.parseColor("#3A4048"),
            lamp, alpha
        )
        canvas.drawPath(path, fill)
        fill.color = lampAlpha(
            if (copper) Color.parseColor("#6A3010") else Color.parseColor("#101214"),
            lamp, alpha
        )
        canvas.drawOval(cx - halfW * 0.92f, y + hBell * 0.78f, cx + halfW * 0.92f, y + hBell * 1.12f, fill)
        fill.color = Color.argb((210 * alpha).toInt().coerceIn(0, 255), 6, 6, 8)
        canvas.drawOval(cx - halfW * 0.50f, y + hBell * 0.88f, cx + halfW * 0.50f, y + hBell * 1.08f, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 1.15f
        stroke.color = lampAlpha(Color.parseColor("#D8C8B0"), lamp, alpha * 0.75f)
        canvas.drawPath(path, stroke)
    }

    private fun flame(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        w: Float,
        h: Float,
        alpha: Float,
        tSec: Float,
        kind: String
    ) {
        val flick = 0.80f + 0.20f * sin((tSec * 33f + cx * 0.07f).toDouble()).toFloat()
        val len = h * flick
        val (c0, c1, c2) = when (kind) {
            "raptor", "ch4" -> Triple(Color.rgb(70, 160, 255), Color.rgb(170, 220, 255), Color.rgb(240, 250, 255))
            "rs25" -> Triple(Color.rgb(110, 175, 255), Color.rgb(200, 230, 255), Color.rgb(255, 255, 255))
            "srb" -> Triple(Color.rgb(255, 78, 12), Color.rgb(255, 160, 50), Color.rgb(255, 235, 190))
            "rd107" -> Triple(Color.rgb(255, 70, 16), Color.rgb(255, 140, 36), Color.rgb(255, 215, 110))
            "mvac" -> Triple(Color.rgb(255, 96, 24), Color.rgb(255, 175, 64), Color.rgb(255, 236, 160))
            else -> Triple(Color.rgb(255, 64, 8), Color.rgb(255, 128, 28), Color.rgb(255, 214, 110))
        }
        fun wash(c: Int, a: Float): Int = Color.argb(
            (a * alpha * 255f).toInt().coerceIn(0, 255),
            Color.red(c), Color.green(c), Color.blue(c)
        )
        val plume = Path()
        plume.moveTo(cx - w * 0.70f, baseY)
        plume.quadTo(cx - w * 0.18f, baseY + len * 0.42f, cx, baseY + len)
        plume.quadTo(cx + w * 0.18f, baseY + len * 0.42f, cx + w * 0.70f, baseY)
        plume.close()
        fill.shader = null
        fill.color = wash(c0, if (kind == "srb") 0.70f else 0.52f)
        canvas.drawPath(plume, fill)
        val core = Path()
        core.moveTo(cx - w * 0.30f, baseY)
        core.quadTo(cx, baseY + len * 0.58f, cx + w * 0.30f, baseY)
        core.close()
        fill.color = wash(c1, 0.88f)
        canvas.drawPath(core, fill)
        fill.color = wash(c2, 0.96f)
        canvas.drawCircle(cx, baseY + len * 0.16f, w * 0.15f, fill)
    }

    private fun fuelOf(tSec: Float, launch: LaunchSnapshot?, stage: Int) =
        FlightProfiles.fuelRemain(tSec, launch, stage)

    private fun burning(tSec: Float, launch: LaunchSnapshot?, stage: Int, sep: Float): Boolean {
        if (tSec < 0f) return false
        val spec = VehicleCatalog.spec(launch)
        val tot = if (stage >= 2) spec.s2Engines else spec.s1Engines
        return FlightProfiles.enginesLit(tSec, launch, stage, tot) > 0
    }

    private fun falcon(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        cores: Int,
        skin: TelemetrySkin.Tokens,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot?
    ) {
        val white = lampAlpha(Color.parseColor("#E6E6E8"), lamp, alpha)
        val black = lampAlpha(Color.parseColor("#1A1A1A"), lamp, alpha)
        val strokeC = lampAlpha(skin.accent, lamp, alpha * 0.85f)
        val sep = FlightProfiles.sepTime(launch)
        val drawS1 = stage == 1
        val drawS2 = stage == 2 || (stage == 1 && !separated)
        val s1H = if (drawS2 && drawS1) h * 0.54f else if (drawS1) h * 0.92f else 0f
        val s2H = if (drawS1 && drawS2) h * 0.26f else if (drawS2) h * 0.62f else 0f
        val fairH = if (drawS2) (if (drawS1) h * 0.20f else h * 0.38f) else 0f
        val coreW = h * 0.070f
        val offsets = if (cores >= 3) floatArrayOf(-coreW * 2.15f, 0f, coreW * 2.15f) else floatArrayOf(0f)
        val s1Top = baseY - s1H
        val on = burning(tSec, launch, stage, sep)
        fun core(x: Float, sideCore: Boolean) {
            val top = if (sideCore && drawS2) s1Top else if (drawS1) s1Top else baseY - s2H - fairH
            val bot = baseY
            fill.color = white
            canvas.drawRoundRect(x - coreW, top, x + coreW, bot, 3f, 3f, fill)
            tanks(canvas, x, top, bot, coreW, fuelOf(tSec, launch, 1), false, lamp, alpha)
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = 1.5f
            stroke.color = strokeC
            canvas.drawRoundRect(x - coreW, top, x + coreW, bot, 3f, 3f, stroke)
            fill.color = black
            if (sideCore) {
                val noseH = coreW * 1.65f
                ogive(canvas, x, top, top - noseH, coreW, white, strokeC)
            } else {
                canvas.drawRect(x - coreW, top, x + coreW, top + h * 0.018f, fill)
            }
            canvas.drawRect(x - coreW * 1.05f, bot - h * 0.018f, x + coreW * 1.05f, bot, fill)
            bell(canvas, x - coreW * 0.42f, bot, coreW * 0.22f, h * 0.028f, lamp, alpha, false)
            bell(canvas, x, bot, coreW * 0.22f, h * 0.028f, lamp, alpha, false)
            bell(canvas, x + coreW * 0.42f, bot, coreW * 0.22f, h * 0.028f, lamp, alpha, false)
            stroke.strokeWidth = (h * 0.010f).coerceIn(1.4f, 3.2f)
            stroke.color = lampAlpha(Color.parseColor("#C8CCD0"), lamp, alpha)
            val attach = bot - h * 0.012f
            val legsOut = separated && FlightProfiles.legsDeployed(launch, tSec, 1)
            val finsOut = separated && tSec >= 158f
            if (legsOut) {
                val legLen = h * 0.13f
                for (side in floatArrayOf(-1f, 1f)) {
                    for (d in floatArrayOf(0.85f, 1.15f)) {
                        val x0 = x + side * coreW * 0.9f
                        val x1 = x + side * coreW * (2.4f + d * 0.35f)
                        val y1 = attach + legLen
                        canvas.drawLine(x0, attach, x1, y1, stroke)
                        fill.color = lampAlpha(Color.parseColor("#D0D4D8"), lamp, alpha)
                        canvas.drawRect(x1 - coreW * 0.22f, y1, x1 + coreW * 0.22f, y1 + h * 0.012f, fill)
                    }
                }
            } else {
                val legLen = s1H.coerceAtLeast(h * 0.4f) * 0.34f
                for (side in floatArrayOf(-1f, 1f)) {
                    for (d in floatArrayOf(0.95f, 1.18f)) {
                        val x0 = x + side * coreW * d
                        val x1 = x + side * coreW * (d + 0.28f)
                        val y1 = attach - legLen
                        canvas.drawLine(x0, attach, x1, y1, stroke)
                        canvas.drawLine(x1, y1, x1 + side * coreW * 0.14f, y1 - h * 0.016f, stroke)
                    }
                }
            }
            if (drawS1) {
                fill.color = lampAlpha(Color.parseColor("#4A4A4A"), lamp, alpha)
                val fin = coreW * (if (finsOut) 0.70f else 0.42f)
                val fy = top + s1H * 0.10f
                val rot = if (finsOut) 0f else 18f
                canvas.save()
                canvas.rotate(-rot, x - coreW, fy)
                canvas.drawRect(x - coreW - fin, fy - fin * 0.40f, x - coreW, fy + fin * 0.40f, fill)
                canvas.restore()
                canvas.save()
                canvas.rotate(rot, x + coreW, fy)
                canvas.drawRect(x + coreW, fy - fin * 0.40f, x + coreW + fin, fy + fin * 0.40f, fill)
                canvas.restore()
            }
            if (on && drawS1) flame(canvas, x, bot, coreW * 1.8f, h * 0.20f, alpha, tSec, "merlin")
        }
        if (drawS1) {
            for (i in offsets.indices) core(cx + offsets[i], cores >= 3 && i != 1)
        }
        if (drawS2) {
            val s2Bot = if (drawS1) s1Top else baseY
            val s2Top = s2Bot - s2H
            val s2W = coreW * 0.78f
            fill.color = white
            canvas.drawRoundRect(cx - s2W, s2Top, cx + s2W, s2Bot, 3f, 3f, fill)
            tanks(canvas, cx, s2Top, s2Bot, s2W, fuelOf(tSec, launch, 2), false, lamp, alpha)
            stroke.strokeWidth = 1.5f
            stroke.color = strokeC
            canvas.drawRoundRect(cx - s2W, s2Top, cx + s2W, s2Bot, 3f, 3f, stroke)
            if (!drawS1) {
                fill.color = black
                canvas.drawRect(cx - s2W * 0.7f, s2Bot - h * 0.03f, cx + s2W * 0.7f, s2Bot, fill)
                bell(canvas, cx, s2Bot, s2W * 0.55f, h * 0.045f, lamp, alpha, false)
            }
            ogive(canvas, cx, s2Top, s2Top - fairH, s2W, white, strokeC)
            if (on && !drawS1) flame(canvas, cx, s2Bot + h * 0.045f, s2W * 1.6f, h * 0.16f, alpha, tSec, "mvac")
        }
    }

    private fun sls(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        launch: LaunchSnapshot,
        skin: TelemetrySkin.Tokens,
        lamp: Float,
        alpha: Float
    ) {
        val orange = lampAlpha(Color.parseColor("#C45C26"), lamp, alpha)
        val white = lampAlpha(Color.parseColor("#E8E8E8"), lamp, alpha)
        val dark = lampAlpha(Color.parseColor("#2A3038"), lamp, alpha)
        val strokeC = lampAlpha(skin.accent, lamp, alpha * 0.85f)
        val sep = FlightProfiles.sepTime(launch)
        val drawCore = stage == 1
        val drawUpper = stage == 2 || (stage == 1 && !separated)
        val coreW = h * 0.085f
        val srbW = h * 0.058f
        val coreH = if (drawUpper && drawCore) h * 0.58f else if (drawCore) h * 0.90f else 0f
        val coreTop = baseY - coreH
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 1.5f
        if (drawCore) {
            VehicleOutline.capsule(canvas, cx, coreTop, baseY, coreW, fill, stroke, orange, strokeC)
            tanks(canvas, cx, coreTop, baseY, coreW, fuelOf(tSec, launch, 1), false, lamp, alpha)
            bell(canvas, cx - coreW * 0.38f, baseY, coreW * 0.28f, h * 0.032f, lamp, alpha, true)
            bell(canvas, cx + coreW * 0.38f, baseY, coreW * 0.28f, h * 0.032f, lamp, alpha, true)
            if (!separated) {
                for (side in floatArrayOf(-1f, 1f)) {
                    val x = cx + side * (coreW + srbW + h * 0.006f)
                    val srbTop = coreTop - h * 0.02f
                    srbFrustumOgive(canvas, x, baseY, srbTop, srbW, white, strokeC)
                    if (tSec >= 0f && tSec < sep) {
                        flame(canvas, x, baseY, srbW * 1.8f, h * 0.22f, alpha, tSec, "srb")
                    }
                }
            }
            if (burning(tSec, launch, 1, sep) && drawCore) {
                flame(canvas, cx, baseY, coreW * 1.5f, h * 0.18f, alpha, tSec, "rs25")
            }
        }
        if (drawUpper) {
            val uBot = if (drawCore) coreTop else baseY
            val icpsH = if (drawCore) h * 0.10f else h * 0.22f
            val icpsTop = uBot - icpsH
            fill.color = dark
            canvas.drawRoundRect(cx - coreW * 0.72f, icpsTop, cx + coreW * 0.72f, uBot, 2f, 2f, fill)
            tanks(canvas, cx, icpsTop, uBot, coreW * 0.72f, fuelOf(tSec, launch, 2), false, lamp, alpha)
            stroke.color = strokeC
            canvas.drawRoundRect(cx - coreW * 0.72f, icpsTop, cx + coreW * 0.72f, uBot, 2f, 2f, stroke)
            val capH = if (drawCore) h * 0.09f else h * 0.20f
            val capTop = icpsTop - capH
            path.reset()
            path.moveTo(cx - coreW * 0.70f, icpsTop)
            path.lineTo(cx - coreW * 0.42f, capTop)
            path.lineTo(cx + coreW * 0.42f, capTop)
            path.lineTo(cx + coreW * 0.70f, icpsTop)
            path.close()
            fill.color = white
            canvas.drawPath(path, fill)
            stroke.color = strokeC
            canvas.drawPath(path, stroke)
            val lasH = if (drawCore) h * 0.11f else h * 0.24f
            val lasBot = capTop
            val lasTop = lasBot - lasH
            fill.color = white
            canvas.drawRect(cx - coreW * 0.10f, lasTop + lasH * 0.18f, cx + coreW * 0.10f, lasBot, fill)
            stroke.color = strokeC
            canvas.drawLine(cx - coreW * 0.28f, lasBot, cx - coreW * 0.08f, lasTop + lasH * 0.28f, stroke)
            canvas.drawLine(cx + coreW * 0.28f, lasBot, cx + coreW * 0.08f, lasTop + lasH * 0.28f, stroke)
            ogive(canvas, cx, lasTop + lasH * 0.22f, lasTop, coreW * 0.16f, white, strokeC)
            if (burning(tSec, launch, 2, sep) && !drawCore) {
                flame(canvas, cx, uBot, coreW * 1.1f, h * 0.13f, alpha, tSec, "rs25")
            }
        }
    }

    private fun soyuz(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        skin: TelemetrySkin.Tokens,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot?
    ) {
        val gray = lampAlpha(Color.parseColor("#D2CDBE"), lamp, alpha)
        val rust = lampAlpha(Color.parseColor("#B86A28"), lamp, alpha)
        val dark = lampAlpha(Color.parseColor("#3A3A38"), lamp, alpha)
        val strokeC = lampAlpha(skin.accent, lamp, alpha * 0.9f)
        val sep = FlightProfiles.sepTime(launch)
        val coreW = h * 0.072f
        val drawBoost = stage == 1 && !separated
        val drawCore = stage == 1
        val drawUpper = stage == 2 || (stage == 1 && !separated)
        val coreH = if (drawUpper && drawCore) h * 0.50f else if (drawCore) h * 0.90f else 0f
        val coreTop = baseY - coreH
        val fuel = fuelOf(tSec, launch, 1)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 1.5f
        if (drawBoost) {
            val bW = coreW * 0.70f
            for (side in floatArrayOf(-1f, 1f)) {
                for (d in floatArrayOf(1.55f, 2.15f)) {
                    val x = cx + side * coreW * d
                    val tip = coreTop + coreH * 0.16f
                    path.reset()
                    path.moveTo(x - bW, baseY)
                    path.lineTo(x - bW * 0.42f, tip)
                    path.lineTo(x + bW * 0.42f, tip)
                    path.lineTo(x + bW, baseY)
                    path.close()
                    fill.color = gray
                    canvas.drawPath(path, fill)
                    canvas.save()
                    // Stamp 85: rectangular HW-safe clip for pre-separation booster tanks.
                    canvas.clipRect(x - bW, tip, x + bW, baseY)
                    tanks(canvas, x, tip, baseY, bW * 0.78f, fuel, false, lamp, alpha)
                    canvas.restore()
                    stroke.color = strokeC
                    canvas.drawPath(path, stroke)
                    fill.color = rust
                    canvas.drawRect(x - bW * 0.22f, tip, x + bW * 0.22f, tip + h * 0.018f, fill)
                    if (burning(tSec, launch, 1, sep)) {
                        flame(canvas, x, baseY, bW * 1.15f, h * 0.10f, alpha, tSec, "rd107")
                    }
                }
            }
        }
        if (drawCore) {
            fill.color = gray
            canvas.drawRoundRect(cx - coreW, coreTop, cx + coreW, baseY, 2f, 2f, fill)
            tanks(canvas, cx, coreTop, baseY, coreW, fuel, false, lamp, alpha)
            stroke.color = strokeC
            canvas.drawRoundRect(cx - coreW, coreTop, cx + coreW, baseY, 2f, 2f, stroke)
            stroke.strokeWidth = 2.2f
            stroke.color = dark
            canvas.drawLine(cx - coreW * 1.35f, baseY, cx + coreW * 1.35f, baseY, stroke)
            canvas.drawLine(cx, baseY - coreW * 0.18f, cx, baseY + coreW * 0.55f, stroke)
            if (burning(tSec, launch, 1, sep)) {
                flame(canvas, cx, baseY, coreW * 1.6f, h * 0.12f, alpha, tSec, "rd107")
            }
        }
        if (drawUpper) {
            val uBot = if (drawCore) coreTop else baseY
            val shroudH = if (drawCore) h * 0.28f else h * 0.62f
            val sW = coreW * 1.05f
            fill.color = gray
            canvas.drawRoundRect(cx - sW * 0.72f, uBot - shroudH * 0.42f, cx + sW * 0.72f, uBot, 2f, 2f, fill)
            tanks(canvas, cx, uBot - shroudH * 0.42f, uBot, sW * 0.72f, fuelOf(tSec, launch, 2), false, lamp, alpha)
            stroke.color = strokeC
            stroke.strokeWidth = 1.5f
            canvas.drawRoundRect(cx - sW * 0.72f, uBot - shroudH * 0.42f, cx + sW * 0.72f, uBot, 2f, 2f, stroke)
            ogive(canvas, cx, uBot - shroudH * 0.42f, uBot - shroudH, sW * 0.72f, gray, strokeC)
            if (burning(tSec, launch, 2, sep) && !drawCore) {
                flame(canvas, cx, uBot, coreW * 1.3f, h * 0.12f, alpha, tSec, "rd107")
            }
        }
    }

    private fun gridFins(
        canvas: Canvas,
        cx: Float,
        y: Float,
        bW: Float,
        h: Float,
        deployed: Boolean,
        dark: Int,
        strokeC: Int
    ) {
        val finW = if (deployed) bW * 1.15f else bW * 0.28f
        val finH = h * 0.055f
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 1.1f
        stroke.color = strokeC
        for (side in floatArrayOf(-1f, 1f)) {
            val left = if (side < 0f) cx - bW - finW else cx + bW
            val right = left + finW
            val top = y - finH * 0.5f
            val bot = y + finH * 0.5f
            fill.color = dark
            canvas.drawRect(left, top, right, bot, fill)
            canvas.drawRect(left, top, right, bot, stroke)
            val cols = if (deployed) 4 else 2
            val rows = 3
            for (c in 1 until cols) {
                val x = left + finW * c / cols
                canvas.drawLine(x, top, x, bot, stroke)
            }
            for (r in 1 until rows) {
                val yy = top + finH * r / rows
                canvas.drawLine(left, yy, right, yy, stroke)
            }
        }
    }

    private fun starship(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        skin: TelemetrySkin.Tokens,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot?
    ) {
        val steel = lampAlpha(Color.parseColor("#C4C8CC"), lamp, alpha)
        val strokeC = lampAlpha(skin.accent, lamp, alpha * 0.85f)
        val dark = lampAlpha(Color.parseColor("#3A3C40"), lamp, alpha)
        val sep = FlightProfiles.sepTime(launch)
        val drawB = stage == 1
        val drawS = stage == 2 || (stage == 1 && !separated)
        val bH = if (drawS && drawB) h * 0.58f else if (drawB) h * 0.94f else 0f
        val sH = if (drawB && drawS) h * 0.42f else if (drawS) h * 0.94f else 0f
        val bW = h * 0.11f
        val sW = h * 0.095f
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 1.6f
        if (drawB) {
            val top = baseY - bH
            fill.color = steel
            canvas.drawRoundRect(cx - bW, top, cx + bW, baseY, 6f, 6f, fill)
            tanks(canvas, cx, top, baseY, bW, fuelOf(tSec, launch, 1), true, lamp, alpha)
            stroke.color = strokeC
            canvas.drawRoundRect(cx - bW, top, cx + bW, baseY, 6f, 6f, stroke)
            gridFins(canvas, cx, top + bH * 0.16f, bW, h, separated, dark, strokeC)
            for (k in floatArrayOf(-0.62f, -0.31f, 0f, 0.31f, 0.62f)) {
                bell(canvas, cx + bW * k, baseY, bW * 0.14f, h * 0.022f, lamp, alpha, false)
            }
            if (burning(tSec, launch, 1, sep)) {
                flame(canvas, cx, baseY, bW * 1.6f, h * 0.18f, alpha, tSec, "raptor")
            }
        }
        if (drawS) {
            val bot = if (drawB) baseY - bH else baseY
            val top = bot - sH
            fill.color = steel
            canvas.drawRoundRect(cx - sW, top + sH * 0.12f, cx + sW, bot, 5f, 5f, fill)
            tanks(canvas, cx, top + sH * 0.12f, bot, sW, fuelOf(tSec, launch, 2), true, lamp, alpha)
            stroke.color = strokeC
            canvas.drawRoundRect(cx - sW, top + sH * 0.12f, cx + sW, bot, 5f, 5f, stroke)
            ogive(canvas, cx, top + sH * 0.12f, top, sW, steel, strokeC)
            fill.color = steel
            canvas.drawRect(cx - sW * 1.55f, bot - sH * 0.22f, cx - sW, bot - sH * 0.08f, fill)
            canvas.drawRect(cx + sW, bot - sH * 0.22f, cx + sW * 1.55f, bot - sH * 0.08f, fill)
            canvas.drawRect(cx - sW * 1.35f, top + sH * 0.18f, cx - sW, top + sH * 0.32f, fill)
            canvas.drawRect(cx + sW, top + sH * 0.18f, cx + sW * 1.35f, top + sH * 0.32f, fill)
            if (!drawB) pez(canvas, cx, bot, sH, sW, tSec, launch, alpha)
            if (burning(tSec, launch, 2, sep) && !drawB) {
                flame(canvas, cx, bot, sW * 1.2f, h * 0.14f, alpha, tSec, "raptor")
            }
        }
    }

    private fun pez(
        canvas: Canvas,
        cx: Float,
        bot: Float,
        sH: Float,
        sW: Float,
        tSec: Float,
        launch: LaunchSnapshot?,
        alpha: Float
    ) {
        val deploy = FlightProfiles.events(launch).firstOrNull { "DEPLOY" in it.second.uppercase() }?.first ?: return
        if (tSec < deploy || tSec > deploy + 110f) return
        val u = ((tSec - deploy) / 110f).coerceIn(0f, 1f)
        val count = if (MissionFacts.isFlight13(launch)) 20 else 8
        val shown = (1 + (u * (count - 1)).toInt()).coerceIn(1, count)
        val bayX = cx + sW * 1.05f
        val bayY = bot - sH * 0.30f
        for (i in 0 until shown) {
            val drift = (i + 1) * sW * 0.42f * (0.25f + 0.75f * u)
            val yOff = ((i % 5) - 2) * sH * 0.028f
            val a = (210f * alpha * (1f - u * 0.35f)).toInt().coerceIn(40, 230)
            fill.color = Color.argb(a, 70, 210, 130)
            val sl = sW * 0.48f
            val sh = sH * 0.028f
            canvas.drawRoundRect(bayX + drift, bayY + yOff, bayX + drift + sl, bayY + yOff + sh, 2f, 2f, fill)
        }
    }

    private fun electron(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        skin: TelemetrySkin.Tokens,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot?
    ) {
        val carbon = lampAlpha(Color.parseColor("#1C1C1C"), lamp, alpha)
        val strokeC = lampAlpha(Color.parseColor("#8A8A8A"), lamp, alpha)
        val sep = FlightProfiles.sepTime(launch)
        val drawS1 = stage == 1
        val drawS2 = stage == 2 || (stage == 1 && !separated)
        val w = h * 0.048f
        val s1H = if (drawS2 && drawS1) h * 0.58f else if (drawS1) h * 0.92f else 0f
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 1.3f
        if (drawS1) {
            fill.color = carbon
            canvas.drawRoundRect(cx - w, baseY - s1H, cx + w, baseY, 2f, 2f, fill)
            tanks(canvas, cx, baseY - s1H, baseY, w, fuelOf(tSec, launch, 1), false, lamp, alpha)
            stroke.color = strokeC
            canvas.drawRoundRect(cx - w, baseY - s1H, cx + w, baseY, 2f, 2f, stroke)
            bell(canvas, cx, baseY, w * 0.7f, h * 0.028f, lamp, alpha, false)
            if (burning(tSec, launch, 1, sep)) flame(canvas, cx, baseY, w * 2.2f, h * 0.12f, alpha, tSec, "merlin")
        }
        if (drawS2) {
            val bot = if (drawS1) baseY - s1H else baseY
            val s2H = if (drawS1) h * 0.26f else h * 0.62f
            fill.color = carbon
            canvas.drawRoundRect(cx - w * 0.78f, bot - s2H, cx + w * 0.78f, bot, 2f, 2f, fill)
            tanks(canvas, cx, bot - s2H, bot, w * 0.78f, fuelOf(tSec, launch, 2), false, lamp, alpha)
            stroke.color = strokeC
            canvas.drawRoundRect(cx - w * 0.78f, bot - s2H, cx + w * 0.78f, bot, 2f, 2f, stroke)
            ogive(canvas, cx, bot - s2H, bot - s2H - (if (drawS1) h * 0.16f else h * 0.32f), w * 0.78f, carbon, strokeC)
            if (burning(tSec, launch, 2, sep) && !drawS1) flame(canvas, cx, bot, w * 1.6f, h * 0.10f, alpha, tSec, "merlin")
        }
    }

    private fun glenn(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        skin: TelemetrySkin.Tokens,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot?
    ) {
        val navy = lampAlpha(Color.parseColor("#1A2430"), lamp, alpha)
        val body = lampAlpha(Color.parseColor("#C5CCD3"), lamp, alpha)
        val strokeC = lampAlpha(skin.accent, lamp, alpha * 0.9f)
        val sep = FlightProfiles.sepTime(launch)
        val drawS1 = stage == 1
        val drawS2 = stage == 2 || (stage == 1 && !separated)
        val w = h * 0.095f
        val s1H = if (drawS2 && drawS1) h * 0.58f else if (drawS1) h * 0.92f else 0f
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 1.6f
        if (drawS1) {
            val top = baseY - s1H
            fill.color = body
            canvas.drawRoundRect(cx - w, top, cx + w, baseY, 5f, 5f, fill)
            tanks(canvas, cx, top, baseY, w, fuelOf(tSec, launch, 1), true, lamp, alpha)
            stroke.color = strokeC
            canvas.drawRoundRect(cx - w, top, cx + w, baseY, 5f, 5f, stroke)
            fill.color = navy
            canvas.drawRect(cx - w, top, cx + w, top + h * 0.03f, fill)
            for (k in floatArrayOf(-0.55f, -0.18f, 0.18f, 0.55f)) {
                bell(canvas, cx + w * k, baseY, w * 0.16f, h * 0.030f, lamp, alpha, false)
            }
            if (burning(tSec, launch, 1, sep)) flame(canvas, cx, baseY, w * 1.3f, h * 0.13f, alpha, tSec, "ch4")
        }
        if (drawS2) {
            val bot = if (drawS1) baseY - s1H else baseY
            val s2H = if (drawS1) h * 0.22f else h * 0.58f
            val sw = w * 0.78f
            fill.color = body
            canvas.drawRoundRect(cx - sw, bot - s2H, cx + sw, bot, 4f, 4f, fill)
            tanks(canvas, cx, bot - s2H, bot, sw, fuelOf(tSec, launch, 2), true, lamp, alpha)
            stroke.color = strokeC
            canvas.drawRoundRect(cx - sw, bot - s2H, cx + sw, bot, 4f, 4f, stroke)
            ogive(canvas, cx, bot - s2H, bot - s2H - (if (drawS1) h * 0.18f else h * 0.38f), sw, body, strokeC)
            if (burning(tSec, launch, 2, sep) && !drawS1) {
                flame(canvas, cx - sw * 0.35f, bot, sw * 0.7f, h * 0.12f, alpha, tSec, "ch4")
                flame(canvas, cx + sw * 0.35f, bot, sw * 0.7f, h * 0.12f, alpha, tSec, "ch4")
            }
        }
    }

    private fun ariane(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        skin: TelemetrySkin.Tokens,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot?
    ) {
        val white = lampAlpha(Color.parseColor("#E6E6E8"), lamp, alpha)
        val black = lampAlpha(Color.parseColor("#222222"), lamp, alpha)
        val strokeC = lampAlpha(skin.accent, lamp, alpha * 0.85f)
        val sep = FlightProfiles.sepTime(launch)
        val drawS1 = stage == 1
        val drawS2 = stage == 2 || (stage == 1 && !separated)
        val coreW = h * 0.07f
        val s1H = if (drawS2 && drawS1) h * 0.58f else if (drawS1) h * 0.92f else 0f
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 1.5f
        if (drawS1) {
            fill.color = black
            canvas.drawRoundRect(cx - coreW, baseY - s1H, cx + coreW, baseY, 3f, 3f, fill)
            tanks(canvas, cx, baseY - s1H, baseY, coreW, fuelOf(tSec, launch, 1), false, lamp, alpha)
            stroke.color = strokeC
            canvas.drawRoundRect(cx - coreW, baseY - s1H, cx + coreW, baseY, 3f, 3f, stroke)
            if (!separated) {
                for (side in floatArrayOf(-1f, 1f)) {
                    val x = cx + side * (coreW + h * 0.042f)
                    val bw = h * 0.032f
                    srbFrustumOgive(canvas, x, baseY, baseY - s1H * 0.82f, bw, white, strokeC)
                    if (tSec >= 0f && tSec < sep) flame(canvas, x, baseY, bw * 1.8f, h * 0.12f, alpha, tSec, "srb")
                }
            }
            bell(canvas, cx, baseY, coreW * 0.62f, h * 0.050f, lamp, alpha, true)
            if (burning(tSec, launch, 1, sep)) flame(canvas, cx, baseY + h * 0.048f, coreW * 1.5f, h * 0.14f, alpha, tSec, "rs25")
        }
        if (drawS2) {
            val bot = if (drawS1) baseY - s1H else baseY
            val s2H = if (drawS1) h * 0.22f else h * 0.50f
            fill.color = white
            canvas.drawRoundRect(cx - coreW * 0.72f, bot - s2H, cx + coreW * 0.72f, bot, 3f, 3f, fill)
            tanks(canvas, cx, bot - s2H, bot, coreW * 0.72f, fuelOf(tSec, launch, 2), false, lamp, alpha)
            stroke.color = strokeC
            canvas.drawRoundRect(cx - coreW * 0.72f, bot - s2H, cx + coreW * 0.72f, bot, 3f, 3f, stroke)
            ogive(canvas, cx, bot - s2H, bot - s2H - (if (drawS1) h * 0.20f else h * 0.44f), coreW * 0.72f, white, strokeC)
            bell(canvas, cx, bot, coreW * 0.48f, h * 0.055f, lamp, alpha, true)
            if (burning(tSec, launch, 2, sep) && !drawS1) flame(canvas, cx, bot + h * 0.05f, coreW * 1.2f, h * 0.12f, alpha, tSec, "rs25")
        }
    }

    private fun lm(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        wide: Boolean,
        skin: TelemetrySkin.Tokens,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot?
    ) {
        val white = lampAlpha(Color.parseColor("#D8DCE0"), lamp, alpha)
        val strokeC = lampAlpha(skin.accent, lamp, alpha * 0.85f)
        val sep = FlightProfiles.sepTime(launch)
        val drawS1 = stage == 1
        val drawS2 = stage == 2 || (stage == 1 && !separated)
        val coreW = h * if (wide) 0.10f else 0.07f
        val s1H = if (drawS2 && drawS1) h * 0.56f else if (drawS1) h * 0.92f else 0f
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 1.5f
        if (drawS1) {
            fill.color = white
            canvas.drawRoundRect(cx - coreW, baseY - s1H, cx + coreW, baseY, 3f, 3f, fill)
            tanks(canvas, cx, baseY - s1H, baseY, coreW, fuelOf(tSec, launch, 1), false, lamp, alpha)
            stroke.color = strokeC
            canvas.drawRoundRect(cx - coreW, baseY - s1H, cx + coreW, baseY, 3f, 3f, stroke)
            if (!separated) {
                val nBoost = if (wide) 4 else 2
                for (i in 0 until nBoost) {
                    val side = if (i < nBoost / 2) -1f else 1f
                    val k = if (nBoost == 4) (0.55f + (i % 2) * 0.55f) else 1.05f
                    val x = cx + side * coreW * (1.15f + k * 0.15f)
                    val bw = coreW * 0.38f
                    fill.color = white
                    canvas.drawRoundRect(x - bw, baseY - s1H * 0.78f, x + bw, baseY, 3f, 3f, fill)
                    tanks(canvas, x, baseY - s1H * 0.78f, baseY, bw, fuelOf(tSec, launch, 1), false, lamp, alpha)
                    stroke.color = strokeC
                    canvas.drawRoundRect(x - bw, baseY - s1H * 0.78f, x + bw, baseY, 3f, 3f, stroke)
                    ogive(canvas, x, baseY - s1H * 0.78f, baseY - s1H * 0.88f, bw, white, strokeC)
                    bell(canvas, x - bw * 0.42f, baseY, bw * 0.48f, h * 0.036f, lamp, alpha, false)
                    bell(canvas, x + bw * 0.42f, baseY, bw * 0.48f, h * 0.036f, lamp, alpha, false)
                    if (tSec >= 0f && tSec < sep) {
                        flame(canvas, x, baseY + h * 0.034f, bw * 1.2f, h * 0.09f, alpha, tSec, "merlin")
                    }
                }
            }
            bell(canvas, cx - coreW * 0.36f, baseY, coreW * 0.28f, h * 0.040f, lamp, alpha, true)
            bell(canvas, cx + coreW * 0.36f, baseY, coreW * 0.28f, h * 0.040f, lamp, alpha, true)
            if (burning(tSec, launch, 1, sep)) {
                flame(canvas, cx, baseY + h * 0.038f, coreW, h * 0.11f, alpha, tSec, "rs25")
            }
        }
        if (drawS2) {
            val bot = if (drawS1) baseY - s1H else baseY
            val s2H = if (drawS1) h * 0.24f else h * 0.55f
            fill.color = white
            canvas.drawRoundRect(cx - coreW * 0.72f, bot - s2H, cx + coreW * 0.72f, bot, 3f, 3f, fill)
            tanks(canvas, cx, bot - s2H, bot, coreW * 0.72f, fuelOf(tSec, launch, 2), false, lamp, alpha)
            stroke.color = strokeC
            canvas.drawRoundRect(cx - coreW * 0.72f, bot - s2H, cx + coreW * 0.72f, bot, 3f, 3f, stroke)
            ogive(canvas, cx, bot - s2H, bot - s2H - (if (drawS1) h * 0.20f else h * 0.40f), coreW * 0.72f, white, strokeC)
            bell(canvas, cx, bot, coreW * 0.40f, h * 0.048f, lamp, alpha, true)
            if (burning(tSec, launch, 2, sep) && !drawS1) flame(canvas, cx, bot + h * 0.046f, coreW, h * 0.11f, alpha, tSec, "rs25")
        }
    }

    private fun h3(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        skin: TelemetrySkin.Tokens,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot?
    ) {
        val white = lampAlpha(Color.parseColor("#E8E4DC"), lamp, alpha)
        val orange = lampAlpha(Color.parseColor("#C45C26"), lamp, alpha)
        val strokeC = lampAlpha(skin.accent, lamp, alpha * 0.85f)
        val sep = FlightProfiles.sepTime(launch)
        val drawS1 = stage == 1
        val drawS2 = stage == 2 || (stage == 1 && !separated)
        val coreW = h * 0.078f
        val s1H = if (drawS2 && drawS1) h * 0.56f else if (drawS1) h * 0.90f else 0f
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 1.5f
        if (drawS1) {
            fill.color = white
            canvas.drawRoundRect(cx - coreW, baseY - s1H, cx + coreW, baseY, 3f, 3f, fill)
            tanks(canvas, cx, baseY - s1H, baseY, coreW, fuelOf(tSec, launch, 1), false, lamp, alpha)
            stroke.color = strokeC
            canvas.drawRoundRect(cx - coreW, baseY - s1H, cx + coreW, baseY, 3f, 3f, stroke)
            fill.color = orange
            canvas.drawRect(cx - coreW, baseY - s1H * 0.22f, cx + coreW, baseY - s1H * 0.18f, fill)
            if (!separated) {
                for (side in floatArrayOf(-1f, 1f)) {
                    val x = cx + side * (coreW + h * 0.040f)
                    val bw = h * 0.030f
                    srbFrustumOgive(canvas, x, baseY, baseY - s1H * 0.78f, bw, white, strokeC)
                    if (tSec >= 0f && tSec < sep) flame(canvas, x, baseY, bw * 1.6f, h * 0.12f, alpha, tSec, "srb")
                }
            }
            bell(canvas, cx - coreW * 0.32f, baseY, coreW * 0.28f, h * 0.042f, lamp, alpha, true)
            bell(canvas, cx + coreW * 0.32f, baseY, coreW * 0.28f, h * 0.042f, lamp, alpha, true)
            if (burning(tSec, launch, 1, sep)) flame(canvas, cx, baseY + h * 0.04f, coreW * 1.4f, h * 0.13f, alpha, tSec, "rs25")
        }
        if (drawS2) {
            val bot = if (drawS1) baseY - s1H else baseY
            val s2H = if (drawS1) h * 0.22f else h * 0.52f
            fill.color = white
            canvas.drawRoundRect(cx - coreW * 0.72f, bot - s2H, cx + coreW * 0.72f, bot, 3f, 3f, fill)
            tanks(canvas, cx, bot - s2H, bot, coreW * 0.72f, fuelOf(tSec, launch, 2), false, lamp, alpha)
            stroke.color = strokeC
            canvas.drawRoundRect(cx - coreW * 0.72f, bot - s2H, cx + coreW * 0.72f, bot, 3f, 3f, stroke)
            ogive(canvas, cx, bot - s2H, bot - s2H - (if (drawS1) h * 0.20f else h * 0.42f), coreW * 0.85f, white, strokeC)
            bell(canvas, cx, bot, coreW * 0.40f, h * 0.048f, lamp, alpha, true)
            if (burning(tSec, launch, 2, sep) && !drawS1) flame(canvas, cx, bot + h * 0.046f, coreW, h * 0.11f, alpha, tSec, "rs25")
        }
    }

    private fun lvm3(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        skin: TelemetrySkin.Tokens,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot?
    ) {
        val white = lampAlpha(Color.parseColor("#E6E4DC"), lamp, alpha)
        val strokeC = lampAlpha(skin.accent, lamp, alpha * 0.85f)
        val sep = FlightProfiles.sepTime(launch)
        val drawS1 = stage == 1
        val drawS2 = stage == 2 || (stage == 1 && !separated)
        val coreW = h * 0.072f
        val s1H = if (drawS2 && drawS1) h * 0.52f else if (drawS1) h * 0.88f else 0f
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 1.5f
        if (drawS1) {
            fill.color = white
            canvas.drawRoundRect(cx - coreW, baseY - s1H, cx + coreW, baseY, 3f, 3f, fill)
            tanks(canvas, cx, baseY - s1H, baseY, coreW, fuelOf(tSec, launch, 1), false, lamp, alpha)
            stroke.color = strokeC
            canvas.drawRoundRect(cx - coreW, baseY - s1H, cx + coreW, baseY, 3f, 3f, stroke)
            bell(canvas, cx - coreW * 0.32f, baseY, coreW * 0.26f, h * 0.036f, lamp, alpha, false)
            bell(canvas, cx + coreW * 0.32f, baseY, coreW * 0.26f, h * 0.036f, lamp, alpha, false)
            if (!separated) {
                val bw = h * 0.052f
                for (side in floatArrayOf(-1f, 1f)) {
                    val x = cx + side * (coreW + bw + h * 0.006f)
                    srbFrustumOgive(canvas, x, baseY, baseY - s1H * 1.08f, bw, white, strokeC)
                    if (tSec >= 0f && tSec < sep) flame(canvas, x, baseY, bw * 1.7f, h * 0.18f, alpha, tSec, "srb")
                }
            }
            if (burning(tSec, launch, 1, sep)) flame(canvas, cx, baseY, coreW * 1.3f, h * 0.12f, alpha, tSec, "merlin")
        }
        if (drawS2) {
            val bot = if (drawS1) baseY - s1H else baseY
            val s2H = if (drawS1) h * 0.24f else h * 0.55f
            fill.color = white
            canvas.drawRoundRect(cx - coreW * 0.78f, bot - s2H, cx + coreW * 0.78f, bot, 3f, 3f, fill)
            tanks(canvas, cx, bot - s2H, bot, coreW * 0.78f, fuelOf(tSec, launch, 2), false, lamp, alpha)
            stroke.color = strokeC
            canvas.drawRoundRect(cx - coreW * 0.78f, bot - s2H, cx + coreW * 0.78f, bot, 3f, 3f, stroke)
            ogive(canvas, cx, bot - s2H, bot - s2H - (if (drawS1) h * 0.22f else h * 0.42f), coreW * 0.90f, white, strokeC)
            bell(canvas, cx, bot, coreW * 0.42f, h * 0.050f, lamp, alpha, true)
            if (burning(tSec, launch, 2, sep) && !drawS1) flame(canvas, cx, bot + h * 0.048f, coreW, h * 0.11f, alpha, tSec, "rs25")
        }
    }

    private fun twoEngineCore(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        skin: TelemetrySkin.Tokens,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot?,
        bodyC: Int,
        methalox: Boolean,
        srb: Boolean,
        flameKind: String
    ) {
        val strokeC = lampAlpha(skin.accent, lamp, alpha * 0.85f)
        val white = lampAlpha(Color.parseColor("#E6E6E8"), lamp, alpha)
        val sep = FlightProfiles.sepTime(launch)
        val drawS1 = stage == 1
        val drawS2 = stage == 2 || (stage == 1 && !separated)
        val coreW = h * 0.082f
        val s1H = if (drawS2 && drawS1) h * 0.56f else if (drawS1) h * 0.90f else 0f
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 1.5f
        if (drawS1) {
            fill.color = bodyC
            canvas.drawRoundRect(cx - coreW, baseY - s1H, cx + coreW, baseY, 3f, 3f, fill)
            tanks(canvas, cx, baseY - s1H, baseY, coreW, fuelOf(tSec, launch, 1), methalox, lamp, alpha)
            stroke.color = strokeC
            canvas.drawRoundRect(cx - coreW, baseY - s1H, cx + coreW, baseY, 3f, 3f, stroke)
            if (srb && !separated) {
                for (side in floatArrayOf(-1f, 1f)) {
                    val x = cx + side * (coreW + h * 0.036f)
                    val bw = h * 0.028f
                    srbFrustumOgive(canvas, x, baseY, baseY - s1H * 0.72f, bw, white, strokeC)
                    if (tSec >= 0f && tSec < sep) flame(canvas, x, baseY, bw * 1.5f, h * 0.10f, alpha, tSec, "srb")
                }
            }
            bell(canvas, cx - coreW * 0.34f, baseY, coreW * 0.30f, h * 0.040f, lamp, alpha, methalox)
            bell(canvas, cx + coreW * 0.34f, baseY, coreW * 0.30f, h * 0.040f, lamp, alpha, methalox)
            if (burning(tSec, launch, 1, sep)) flame(canvas, cx, baseY + h * 0.038f, coreW * 1.4f, h * 0.13f, alpha, tSec, flameKind)
        }
        if (drawS2) {
            val bot = if (drawS1) baseY - s1H else baseY
            val s2H = if (drawS1) h * 0.22f else h * 0.52f
            fill.color = bodyC
            canvas.drawRoundRect(cx - coreW * 0.70f, bot - s2H, cx + coreW * 0.70f, bot, 3f, 3f, fill)
            tanks(canvas, cx, bot - s2H, bot, coreW * 0.70f, fuelOf(tSec, launch, 2), methalox, lamp, alpha)
            stroke.color = strokeC
            canvas.drawRoundRect(cx - coreW * 0.70f, bot - s2H, cx + coreW * 0.70f, bot, 3f, 3f, stroke)
            ogive(canvas, cx, bot - s2H, bot - s2H - (if (drawS1) h * 0.20f else h * 0.42f), coreW * 0.70f, bodyC, strokeC)
            bell(canvas, cx, bot, coreW * 0.40f, h * 0.048f, lamp, alpha, true)
            if (burning(tSec, launch, 2, sep) && !drawS1) flame(canvas, cx, bot + h * 0.046f, coreW, h * 0.11f, alpha, tSec, flameKind)
        }
    }

    private fun vulcan(
        canvas: Canvas, cx: Float, baseY: Float, h: Float, tSec: Float, stage: Int,
        separated: Boolean, skin: TelemetrySkin.Tokens, lamp: Float, alpha: Float, launch: LaunchSnapshot?
    ) = twoEngineCore(
        canvas, cx, baseY, h, tSec, stage, separated, skin, lamp, alpha, launch,
        lampAlpha(Color.parseColor("#D8DCE2"), lamp, alpha), true, true, "ch4"
    )

    private fun atlas(
        canvas: Canvas, cx: Float, baseY: Float, h: Float, tSec: Float, stage: Int,
        separated: Boolean, skin: TelemetrySkin.Tokens, lamp: Float, alpha: Float, launch: LaunchSnapshot?
    ) = twoEngineCore(
        canvas, cx, baseY, h, tSec, stage, separated, skin, lamp, alpha, launch,
        lampAlpha(Color.parseColor("#C8B8A0"), lamp, alpha), false, true, "merlin"
    )

    private fun firefly(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        skin: TelemetrySkin.Tokens,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot?
    ) {
        val body = lampAlpha(Color.parseColor("#C4CCD4"), lamp, alpha)
        val strokeC = lampAlpha(skin.accent, lamp, alpha * 0.85f)
        val sep = FlightProfiles.sepTime(launch)
        val drawS1 = stage == 1
        val drawS2 = stage == 2 || (stage == 1 && !separated)
        val w = h * 0.070f
        val s1H = if (drawS2 && drawS1) h * 0.56f else if (drawS1) h * 0.90f else 0f
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 1.5f
        if (drawS1) {
            fill.color = body
            canvas.drawRoundRect(cx - w, baseY - s1H, cx + w, baseY, 3f, 3f, fill)
            tanks(canvas, cx, baseY - s1H, baseY, w, fuelOf(tSec, launch, 1), false, lamp, alpha)
            stroke.color = strokeC
            canvas.drawRoundRect(cx - w, baseY - s1H, cx + w, baseY, 3f, 3f, stroke)
            bell(canvas, cx - w * 0.38f, baseY, w * 0.24f, h * 0.032f, lamp, alpha, false)
            bell(canvas, cx + w * 0.38f, baseY, w * 0.24f, h * 0.032f, lamp, alpha, false)
            if (burning(tSec, launch, 1, sep)) flame(canvas, cx, baseY, w * 1.5f, h * 0.12f, alpha, tSec, "merlin")
        }
        if (drawS2) {
            val bot = if (drawS1) baseY - s1H else baseY
            val s2H = if (drawS1) h * 0.24f else h * 0.54f
            fill.color = body
            canvas.drawRoundRect(cx - w * 0.72f, bot - s2H, cx + w * 0.72f, bot, 3f, 3f, fill)
            tanks(canvas, cx, bot - s2H, bot, w * 0.72f, fuelOf(tSec, launch, 2), false, lamp, alpha)
            stroke.color = strokeC
            canvas.drawRoundRect(cx - w * 0.72f, bot - s2H, cx + w * 0.72f, bot, 3f, 3f, stroke)
            ogive(canvas, cx, bot - s2H, bot - s2H - (if (drawS1) h * 0.18f else h * 0.40f), w * 0.72f, body, strokeC)
            bell(canvas, cx, bot, w * 0.40f, h * 0.044f, lamp, alpha, false)
            if (burning(tSec, launch, 2, sep) && !drawS1) flame(canvas, cx, bot + h * 0.042f, w, h * 0.10f, alpha, tSec, "merlin")
        }
    }

    private fun proton(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        skin: TelemetrySkin.Tokens,
        lamp: Float,
        alpha: Float,
        launch: LaunchSnapshot?
    ) {
        val body = lampAlpha(Color.parseColor("#C8C0B0"), lamp, alpha)
        val strokeC = lampAlpha(skin.accent, lamp, alpha * 0.85f)
        val sep = FlightProfiles.sepTime(launch)
        val drawS1 = stage == 1
        val drawS2 = stage == 2 || (stage == 1 && !separated)
        val w = h * 0.090f
        val s1H = if (drawS2 && drawS1) h * 0.54f else if (drawS1) h * 0.88f else 0f
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 1.5f
        if (drawS1) {
            fill.color = body
            canvas.drawRoundRect(cx - w, baseY - s1H, cx + w, baseY, 3f, 3f, fill)
            tanks(canvas, cx, baseY - s1H, baseY, w, fuelOf(tSec, launch, 1), false, lamp, alpha)
            stroke.color = strokeC
            canvas.drawRoundRect(cx - w, baseY - s1H, cx + w, baseY, 3f, 3f, stroke)
            for (k in floatArrayOf(-0.62f, -0.21f, 0.21f, 0.62f)) {
                bell(canvas, cx + w * k, baseY, w * 0.14f, h * 0.028f, lamp, alpha, false)
            }
            if (burning(tSec, launch, 1, sep)) flame(canvas, cx, baseY, w * 1.5f, h * 0.13f, alpha, tSec, "rd107")
        }
        if (drawS2) {
            val bot = if (drawS1) baseY - s1H else baseY
            val s2H = if (drawS1) h * 0.24f else h * 0.54f
            fill.color = body
            canvas.drawRoundRect(cx - w * 0.62f, bot - s2H, cx + w * 0.62f, bot, 3f, 3f, fill)
            tanks(canvas, cx, bot - s2H, bot, w * 0.62f, fuelOf(tSec, launch, 2), false, lamp, alpha)
            stroke.color = strokeC
            canvas.drawRoundRect(cx - w * 0.62f, bot - s2H, cx + w * 0.62f, bot, 3f, 3f, stroke)
            ogive(canvas, cx, bot - s2H, bot - s2H - (if (drawS1) h * 0.20f else h * 0.42f), w * 0.62f, body, strokeC)
            if (burning(tSec, launch, 2, sep) && !drawS1) flame(canvas, cx, bot, w, h * 0.11f, alpha, tSec, "rd107")
        }
    }

    private fun generic(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        h: Float,
        tSec: Float,
        stage: Int,
        separated: Boolean,
        launch: LaunchSnapshot,
        skin: TelemetrySkin.Tokens,
        lamp: Float,
        alpha: Float
    ) {
        val body = lampAlpha(Color.parseColor("#C8D0D6"), lamp, alpha)
        val strokeC = lampAlpha(skin.accent, lamp, alpha * 0.9f)
        val sep = FlightProfiles.sepTime(launch)
        val drawS1 = stage == 1
        val drawS2 = stage == 2 || (stage == 1 && !separated)
        val w = h * 0.075f
        val s1H = if (drawS2 && drawS1) h * 0.55f else if (drawS1) h * 0.92f else 0f
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 1.6f
        if (drawS1) {
            fill.color = body
            canvas.drawRoundRect(cx - w, baseY - s1H, cx + w, baseY, 4f, 4f, fill)
            tanks(canvas, cx, baseY - s1H, baseY, w, fuelOf(tSec, launch, 1), false, lamp, alpha)
            stroke.color = strokeC
            canvas.drawRoundRect(cx - w, baseY - s1H, cx + w, baseY, 4f, 4f, stroke)
        }
        if (drawS2) {
            val bot = if (drawS1) baseY - s1H else baseY
            val s2H = if (drawS1) h * 0.25f else h * 0.58f
            fill.color = body
            canvas.drawRoundRect(cx - w * 0.72f, bot - s2H, cx + w * 0.72f, bot, 3f, 3f, fill)
            tanks(canvas, cx, bot - s2H, bot, w * 0.72f, fuelOf(tSec, launch, 2), false, lamp, alpha)
            stroke.color = strokeC
            canvas.drawRoundRect(cx - w * 0.72f, bot - s2H, cx + w * 0.72f, bot, 3f, 3f, stroke)
            ogive(canvas, cx, bot - s2H, bot - s2H - (if (drawS1) h * 0.20f else h * 0.42f), w * 0.72f, body, strokeC)
        }
    }

    private fun plasma(
        canvas: Canvas,
        cx: Float,
        top: Float,
        bot: Float,
        halfW: Float,
        heat: Float,
        alpha: Float,
        fins: Boolean
    ) {
        if (heat < 0.04f || alpha < 0.05f || halfW < 2f) return
        val now = SystemClock.uptimeMillis() * 0.001f
        val flick = 0.82f + 0.18f * sin((now * 17.3f).toDouble()).toFloat()
        val a = (40 + 170 * heat * flick * alpha).toInt().coerceIn(0, 220)
        val midY = (top + bot) * 0.5f
        val hh = (bot - top).coerceAtLeast(8f)
        fill.shader = RadialGradient(
            cx, midY, halfW * 3.6f,
            intArrayOf(
                Color.argb(a, 255, 240, 255),
                Color.argb((a * 0.75f).toInt(), 255, 60, 180),
                Color.argb((a * 0.45f).toInt(), 90, 50, 255),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.35f, 0.68f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawOval(cx - halfW * 3.0f, top - hh * 0.08f, cx + halfW * 3.0f, bot + hh * 0.16f, fill)
        fill.shader = null
        val wake = hh * (0.28f + 0.55f * heat)
        fill.shader = LinearGradient(
            cx, bot, cx, bot + wake,
            intArrayOf(
                Color.argb((a * 0.85f).toInt(), 255, 220, 255),
                Color.argb((a * 0.40f).toInt(), 100, 70, 255),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.42f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawOval(cx - halfW * 2.3f, bot - hh * 0.05f, cx + halfW * 2.3f, bot + wake, fill)
        fill.shader = null
        if (fins) {
            val g = (70 + 140 * heat * flick * alpha).toInt().coerceIn(0, 210)
            val fy = top + hh * 0.16f
            fill.shader = RadialGradient(
                cx, fy, halfW * 2.8f,
                intArrayOf(
                    Color.argb(g, 180, 210, 255),
                    Color.argb((g * 0.65f).toInt(), 80, 40, 255),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, fy, halfW * 2.6f, fill)
            fill.shader = null
        }
    }
}
