package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

private const val MAX_VERTS = 112

/**
 * Reusable zero-allocation scratch buffer for real-time 120 FPS smooth-Bezier 3D paper airplane rendering.
 */
class PaperPlane3DScratch {
    val lx = FloatArray(MAX_VERTS)
    val ly = FloatArray(MAX_VERTS)
    val lz = FloatArray(MAX_VERTS)
    val rx = FloatArray(MAX_VERTS)
    val ry = FloatArray(MAX_VERTS)
    val rz = FloatArray(MAX_VERTS)
    val sx = FloatArray(MAX_VERTS)
    val sy = FloatArray(MAX_VERTS)

    val path = Path()
    val pathB = Path()
    val creasePath = Path()
    var vertCount = 0

    // Pre-allocated wing vertex index slots (zero per-frame IntArray allocations)
    val rTipIdx = IntArray(2)
    val rRearIdx = IntArray(2)
    val dCornerIn = IntArray(2)
    val dCornerCtrl = IntArray(2)
    val dLeadTan = IntArray(2)
    val dCornerInB = IntArray(2)
    val dCornerCtrlB = IntArray(2)
    val dLeadTanB = IntArray(2)
    val fLeadTan = IntArray(2)
    val fTipCtrl = IntArray(2)
    val fTipBottom = IntArray(2)
    val fRearIn = IntArray(2)
    val fDiagMid = IntArray(2)
    val fElbowCtrl = IntArray(2)
    val fUpperTan = IntArray(2)
    val fTopRidge = IntArray(2)
    val fTopRoundCtrl = IntArray(2)
    val shRearIn = IntArray(2)
    val shDiagMid = IntArray(2)
    val shElbowCtrl = IntArray(2)
    val shUpperTan = IntArray(2)
    val shTopRidge = IntArray(2)
    val brA0 = IntArray(2)
    val brA1 = IntArray(2)
    val brB0 = IntArray(2)
    val brB1 = IntArray(2)
    val brC0 = IntArray(2)
    val brC1 = IntArray(2)

    // Reusable Stroke cache keyed by quantized radiusPx (eliminates per-frame Stroke allocations)
    private var cachedRadiusKey: Int = -1
    var flapShadowStroke: Stroke = Stroke(width = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        private set
    var flapBevelStroke: Stroke = Stroke(width = 0.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        private set
    var flapLobeStroke: Stroke = Stroke(width = 0.7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        private set
    var keelNotchStroke: Stroke = Stroke(width = 1.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        private set

    fun ensureStrokes(radiusPx: Float) {
        val key = (radiusPx * 4f).toInt()
        if (key == cachedRadiusKey) return
        cachedRadiusKey = key
        flapShadowStroke = Stroke(
            width = (radiusPx * 0.056f).coerceIn(1.2f, 2.8f),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
        flapBevelStroke = Stroke(
            width = (radiusPx * 0.020f).coerceIn(0.55f, 1.10f),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
        flapLobeStroke = Stroke(
            width = (radiusPx * 0.018f).coerceIn(0.50f, 1.0f),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
        keelNotchStroke = Stroke(
            width = (radiusPx * 0.026f).coerceIn(0.75f, 1.45f),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    }

    fun reset() {
        vertCount = 0
    }

    fun v(x: Float, y: Float, z: Float): Int {
        val i = vertCount++
        lx[i] = x
        ly[i] = y
        lz[i] = z
        return i
    }

    fun pt(idx: Int): Offset = Offset(sx[idx], sy[idx])
}

// Normalized studio key light (upper-left-front) & cool cyan rim bounce (right-lower-front)
private const val KEY_LX = -0.54f
private const val KEY_LY = 0.56f
private const val KEY_LZ = 0.63f

private const val RIM_LX = 0.72f
private const val RIM_LY = -0.22f
private const val RIM_LZ = 0.66f

private val KEY_H_LEN = sqrt(KEY_LX * KEY_LX + KEY_LY * KEY_LY + (KEY_LZ + 1f) * (KEY_LZ + 1f))
private val KEY_HX = KEY_LX / KEY_H_LEN
private val KEY_HY = KEY_LY / KEY_H_LEN
private val KEY_HZ = (KEY_LZ + 1f) / KEY_H_LEN

private fun safeLinearGradient(
    start: Offset,
    end: Offset,
    colors: List<Color>
): Brush? {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val distSq = dx * dx + dy * dy
    return if (distSq.isFinite() && distSq >= 0.64f) {
        Brush.linearGradient(colors = colors, start = start, end = end)
    } else {
        null
    }
}

private fun safeLinearGradientStops(
    start: Offset,
    end: Offset,
    vararg colorStops: Pair<Float, Color>
): Brush? {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val distSq = dx * dx + dy * dy
    return if (distSq.isFinite() && distSq >= 0.64f) {
        Brush.linearGradient(colorStops = colorStops, start = start, end = end)
    } else {
        null
    }
}

/**
 * Purely procedural, zero-seam, Bezier-sculpted real-time 3D matte-ceramic paper airplane.
 * Designed directly from the reference geometry with strict bilateral symmetry:
 *  - Upper/front outer wings (all the way to the nose tip): pure matte-ceramic pearl white
 *  - Lower/rear exposed inner triangular wing decks: smooth satin steel-blue with fine brushing
 *  - Deep velvety dark-navy central V-trough keel with sculpted M-shaped thick rear profile
 *  - Twin razor-parallel bright cobalt-to-cyan anodized brushed metallic ridge rails + rear glint
 *  - Straight aerodynamic outer leading edges transitioning into pillowy rounded rear wingtips
 *  - Smooth curved mid-converging white wing flap fold lines with soft shadow lip & rim bevel
 *
 * All coordinates transform in true 3D (`bankDeg`, `pitchDeg`, `headingDeg`), support perspective
 * projection, flip cleanly to the sculpted underside when rolled upside down, and morph smoothly
 * during the rocket charge (`wingFold`, `energyGlow`).
 */
fun DrawScope.drawPaperPlane3D(
    center: Offset,
    radiusPx: Float,
    headingDeg: Float,
    bankDeg: Float,
    pitchDeg: Float,
    isDark: Boolean,
    primary: Color,
    secondary: Color,
    scratch: PaperPlane3DScratch,
    wingFold: Float = 0f,
    energyGlow: Float = 0f,
    alpha: Float = 1f
) {
    if (alpha <= 0.004f || radiusPx <= 0.5f) return

    val f = wingFold.coerceIn(0f, 1f)
    val glow = energyGlow.coerceIn(0f, 1f)

    // Balanced sleek aerodynamic dart proportions (strict bilateral symmetry)
    val sTip = 1f + (0.22f - 1f) * f
    val sRidge = 1f + (0.46f - 1f) * f
    val noseY = 1.54f + (1.68f - 1.54f) * f
    val tailY = -0.78f + (-0.74f - (-0.78f)) * f
    val keelZ = -0.49f + (-0.28f - (-0.49f)) * f
    val thick = 0.062f
    val zLift = 0.038f

    val xTip = 0.78f * sTip
    val xRidgeRear = 0.162f * sRidge
    val xRidgeFront = 0.012f * sRidge
    val xKeelHalf = 0.024f * sRidge
    val keelRearY = tailY + (0.11f + (0.04f - 0.11f) * f)
    val noseTipZ = 0.072f
    val ridgeRearZ = 0.122f
    val deckTailZ = -0.024f

    // Linear helper along the exact outer leading edge ray: nose (0, noseY) -> wingtip corner (xTip, tailY + 0.19)
    val leadEndY = tailY + 0.19f
    fun xLeadingAt(y: Float): Float {
        val t = ((noseY - y) / (noseY - leadEndY)).coerceIn(0f, 1f)
        return xTip * t
    }
    // Linear helper along the ridge rail from nose to rear (converges tightly toward nose apex!)
    val ridgeFrontY = noseY - 0.05f
    val ridgeRearY = tailY + 0.06f
    fun xRidgeAt(y: Float): Float {
        val t = ((ridgeFrontY - y) / (ridgeFrontY - ridgeRearY)).coerceIn(0f, 1f)
        return xRidgeFront + (xRidgeRear - xRidgeFront) * t
    }
    fun zRidgeAt(y: Float): Float {
        val t = ((ridgeFrontY - y) / (ridgeFrontY - ridgeRearY)).coerceIn(0f, 1f)
        return noseTipZ + (ridgeRearZ - noseTipZ) * t
    }
    // Exact linear deck height interpolation from nose to tail (keeps flaps flush with zero gap!)
    fun zDeckAt(y: Float): Float {
        val t = ((noseY - y) / (noseY - tailY)).coerceIn(0f, 1f)
        return noseTipZ + (deckTailZ - noseTipZ) * t
    }

    scratch.reset()
    scratch.ensureStrokes(radiusPx)

    // --- Core fuselage & V-trough vertices ---
    val iNoseTop = scratch.v(0f, noseY, noseTipZ)
    val iNoseBot = scratch.v(0f, noseY - 0.03f, noseTipZ - thick * 0.90f)
    val iNoseKeel = scratch.v(0f, noseY - 0.16f, -0.012f)
    val iNoseKeelDeep = scratch.v(0f, noseY - 0.16f, -0.032f)

    val iLR = scratch.v(-xRidgeRear, ridgeRearY, ridgeRearZ)
    val iRR = scratch.v(xRidgeRear, ridgeRearY, ridgeRearZ)
    val iLRb = scratch.v(-xRidgeRear - 0.024f, ridgeRearY - 0.008f, ridgeRearZ - thick)
    val iRRb = scratch.v(xRidgeRear + 0.024f, ridgeRearY - 0.008f, ridgeRearZ - thick)

    val iKbl = scratch.v(-xKeelHalf, keelRearY, keelZ)
    val iKbr = scratch.v(xKeelHalf, keelRearY, keelZ)
    val iKbb = scratch.v(0f, keelRearY - 0.016f, keelZ - thick * 0.88f)
    val iKeelFloorRear = scratch.v(0f, keelRearY + 0.01f, keelZ + 0.012f)

    // Reuse pre-allocated wing index slots from scratch buffer
    val rTipIdx = scratch.rTipIdx
    val rRearIdx = scratch.rRearIdx
    val dCornerIn = scratch.dCornerIn
    val dCornerCtrl = scratch.dCornerCtrl
    val dLeadTan = scratch.dLeadTan
    val dCornerInB = scratch.dCornerInB
    val dCornerCtrlB = scratch.dCornerCtrlB
    val dLeadTanB = scratch.dLeadTanB
    val fLeadTan = scratch.fLeadTan
    val fTipCtrl = scratch.fTipCtrl
    val fTipBottom = scratch.fTipBottom
    val fRearIn = scratch.fRearIn
    val fDiagMid = scratch.fDiagMid
    val fElbowCtrl = scratch.fElbowCtrl
    val fUpperTan = scratch.fUpperTan
    val fTopRidge = scratch.fTopRidge
    val fTopRoundCtrl = scratch.fTopRoundCtrl
    val shRearIn = scratch.shRearIn
    val shDiagMid = scratch.shDiagMid
    val shElbowCtrl = scratch.shElbowCtrl
    val shUpperTan = scratch.shUpperTan
    val shTopRidge = scratch.shTopRidge
    val brA0 = scratch.brA0; val brA1 = scratch.brA1
    val brB0 = scratch.brB0; val brB1 = scratch.brB1
    val brC0 = scratch.brC0; val brC1 = scratch.brC1

    for (sIdx in 0..1) {
        val sign = if (sIdx == 0) -1f else 1f
        val rYFront = ridgeFrontY
        rTipIdx[sIdx] = scratch.v(sign * xRidgeFront, rYFront, noseTipZ + 0.004f)
        rRearIdx[sIdx] = scratch.v(sign * xRidgeRear, ridgeRearY, ridgeRearZ + 0.004f)

        // Exact rounded outer rear base deck geometry (sits cleanly beneath the white flap)
        val deckLeadY = leadEndY
        dLeadTan[sIdx] = scratch.v(sign * xTip, deckLeadY, zDeckAt(deckLeadY))
        dCornerCtrl[sIdx] = scratch.v(sign * (xTip * 1.015f), tailY + 0.008f, deckTailZ - 0.002f)
        dCornerIn[sIdx] = scratch.v(sign * (xTip * 0.81f), tailY, deckTailZ + 0.012f)

        dLeadTanB[sIdx] = scratch.v(sign * (xTip * 0.99f), deckLeadY + 0.006f, zDeckAt(deckLeadY) - thick)
        dCornerCtrlB[sIdx] = scratch.v(sign * (xTip * 1.00f), tailY + 0.016f, deckTailZ - thick - 0.002f)
        dCornerInB[sIdx] = scratch.v(sign * (xTip * 0.80f), tailY + 0.008f, deckTailZ - thick + 0.012f)

        // White outer folded wing flaps = pair of sleek rounded triangles forming a CONCAVE ARROWHEAD silhouette:
        //   - Rear ends shifted wider toward both outer wingtips (xTip * 0.81f)
        //   - Lower apex of the center seam shifted downward (fElbowY = -0.04f)
        //   - Together with the razor-straight diagonal inner edges, both sides carve a crisp inverted-V notch
        // Exposed inner deck beneath forms the wider satin steel-blue brushed rear triangles!
        val fOuterLeadY = tailY + 0.20f
        val fOuterLeadX = xLeadingAt(fOuterLeadY)
        val fRearInY = tailY + 0.036f
        val fRearInX = xTip * 0.81f
        val fElbowY = -0.04f
        val fElbowX = xRidgeAt(fElbowY) + 0.038f * sTip
        val fDiagT = 0.775f
        val fDiagY = fRearInY + (fElbowY - fRearInY) * fDiagT
        val fDiagX = fRearInX + (fElbowX - fRearInX) * fDiagT
        val fTopY = noseY - 0.052f
        val fTopX = xRidgeAt(fTopY) + 0.008f * sRidge
        val fUpperT = 0.125f
        val fUpperY = fElbowY + (fTopY - fElbowY) * fUpperT
        val fUpperX = fElbowX + (fTopX - fElbowX) * fUpperT

        fLeadTan[sIdx] = scratch.v(sign * fOuterLeadX, fOuterLeadY, zDeckAt(fOuterLeadY) + zLift)
        fTipCtrl[sIdx] = scratch.v(sign * (xTip * 1.015f), tailY + 0.008f, deckTailZ + zLift)
        fTipBottom[sIdx] = scratch.v(sign * (xTip * 0.86f), tailY - 0.006f, deckTailZ + zLift + 0.011f)
        fRearIn[sIdx] = scratch.v(sign * fRearInX, fRearInY, zDeckAt(fRearInY) + zLift + 0.012f)
        fDiagMid[sIdx] = scratch.v(sign * fDiagX, fDiagY, zDeckAt(fDiagY) + zLift + 0.008f)
        fElbowCtrl[sIdx] = scratch.v(sign * fElbowX, fElbowY, zDeckAt(fElbowY) + zLift + 0.008f)
        fUpperTan[sIdx] = scratch.v(sign * fUpperX, fUpperY, zRidgeAt(fUpperY) + zLift * 0.56f)
        fTopRidge[sIdx] = scratch.v(sign * fTopX, fTopY, noseTipZ + zLift * 0.24f)
        fTopRoundCtrl[sIdx] = scratch.v(sign * 0.022f * sRidge, noseY - 0.010f, noseTipZ + zLift * 0.18f)

        // Subtle stepped shadow edge right beneath the white flap overlap on the steel-blue deck
        val shOffX = -sign * 0.011f * sTip
        val shOffY = -0.014f
        shRearIn[sIdx] = scratch.v(sign * fRearInX + shOffX, fRearInY + shOffY, zDeckAt(fRearInY) + 0.016f)
        shDiagMid[sIdx] = scratch.v(sign * fDiagX + shOffX, fDiagY + shOffY, zDeckAt(fDiagY) + 0.016f)
        shElbowCtrl[sIdx] = scratch.v(sign * fElbowX + shOffX, fElbowY + shOffY, zDeckAt(fElbowY) + 0.016f)
        shUpperTan[sIdx] = scratch.v(sign * fUpperX + shOffX * 0.4f, fUpperY + shOffY * 0.5f, zRidgeAt(fUpperY) + 0.012f)
        shTopRidge[sIdx] = scratch.v(sign * fTopX, fTopY, noseTipZ + 0.010f)

        // 3 fine brushed sheen lines running longitudinally along the wider satin steel-blue rear deck
        val dY0 = tailY + 0.03f
        val dY1 = -0.44f
        brA0[sIdx] = scratch.v(sign * (xRidgeRear + 0.08f * sTip), dY0, zDeckAt(dY0) + 0.046f)
        brA1[sIdx] = scratch.v(sign * (xRidgeAt(-0.04f) + 0.035f * sTip), -0.04f, zDeckAt(-0.04f) + 0.030f)
        brB0[sIdx] = scratch.v(sign * (xRidgeRear + 0.21f * sTip), dY0, zDeckAt(dY0) + 0.028f)
        brB1[sIdx] = scratch.v(sign * (xRidgeAt(-0.24f) + 0.12f * sTip), -0.24f, zDeckAt(-0.24f) + 0.020f)
        brC0[sIdx] = scratch.v(sign * (xRidgeRear + 0.35f * sTip), dY0, zDeckAt(dY0) + 0.014f)
        brC1[sIdx] = scratch.v(sign * (xRidgeAt(dY1) + 0.24f * sTip), dY1, zDeckAt(dY1) + 0.014f)
    }

    // --- 3D Rotation + Perspective Projection ---
    val bRad = bankDeg * (PI / 180.0)
    val pRad = pitchDeg * (PI / 180.0)
    val hRad = headingDeg * (PI / 180.0)
    val cosB = cos(bRad).toFloat(); val sinB = sin(bRad).toFloat()
    val cosP = cos(pRad).toFloat(); val sinP = sin(pRad).toFloat()
    val cosH = cos(hRad).toFloat(); val sinH = sin(hRad).toFloat()
    val camDist = 5.0f

    val lx = scratch.lx; val ly = scratch.ly; val lz = scratch.lz
    val rx = scratch.rx; val ry = scratch.ry; val rz = scratch.rz
    val sx = scratch.sx; val sy = scratch.sy

    for (i in 0 until scratch.vertCount) {
        val vx = lx[i]; val vy = ly[i]; val vz = lz[i]
        // 1. Axial roll (bank) around nose-to-tail axis (Y)
        val x1 = vx * cosB + vz * sinB
        val y1 = vy
        val z1 = -vx * sinB + vz * cosB
        // 2. Pitch around wingspan axis (X)
        val x2 = x1
        val y2 = y1 * cosP - z1 * sinP
        val z2 = y1 * sinP + z1 * cosP
        // 3. Heading in screen plane (clockwise from straight UP)
        val x3 = x2 * cosH + y2 * sinH
        val y3 = -x2 * sinH + y2 * cosH
        rx[i] = x3; ry[i] = y3; rz[i] = z2
        val persp = (camDist / (camDist - z2)).coerceIn(0.45f, 2.2f)
        sx[i] = center.x + x3 * radiusPx * persp
        sy[i] = center.y - y3 * radiusPx * persp
    }

    // Helper computing normalized camera-space shading scalar for any 3-point plane
    fun shadeFactor(ia: Int, ib: Int, ic: Int): Pair<Float, Float> {
        val e1x = rx[ib] - rx[ia]; val e1y = ry[ib] - ry[ia]; val e1z = rz[ib] - rz[ia]
        val e2x = rx[ic] - rx[ia]; val e2y = ry[ic] - ry[ia]; val e2z = rz[ic] - rz[ia]
        var nx = e1y * e2z - e1z * e2y
        var ny = e1z * e2x - e1x * e2z
        var nz = e1x * e2y - e1y * e2x
        val nLen = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        nx /= nLen; ny /= nLen; nz /= nLen
        if (nz < 0f) {
            nx = -nx; ny = -ny; nz = -nz
        }
        val ndKey = max(0f, nx * KEY_LX + ny * KEY_LY + nz * KEY_LZ)
        val ndRim = max(0f, nx * RIM_LX + ny * RIM_LY + nz * RIM_LZ)
        val s1 = max(0f, nx * KEY_HX + ny * KEY_HY + nz * KEY_HZ)
        val s2 = s1 * s1
        val s4 = s2 * s2
        val s8 = s4 * s4
        val spec = s8 * s8
        return (0.28f + ndKey * 0.62f + ndRim * 0.16f).coerceIn(0f, 1f) to spec
    }

    // Determine whether dorsal (top) side faces the camera
    val d1x = rx[iRR] - rx[iLR]; val d1y = ry[iRR] - ry[iLR]
    val d2x = rx[iNoseTop] - rx[iLR]; val d2y = ry[iNoseTop] - ry[iLR]
    val dorsalZ = d1x * d2y - d1y * d2x
    val isDorsalFacing = dorsalZ > -0.02f

    // Exact matte-ceramic & brushed-blue palettes matched to the reference icon
    val whiteLit = Color(0xFFFFFFFF)
    val whiteMid = if (isDark) Color(0xFFEDF2FA) else Color(0xFFF3F6FC)
    val whiteShade = if (isDark) Color(0xFFD0DCEE) else Color(0xFFD7E2F0)

    val deckDark = if (isDark) Color(0xFF7B94BC) else Color(0xFF8AA2C7)
    val deckMid = if (isDark) Color(0xFFAABED9) else Color(0xFFB7CAE2)
    val deckLit = if (isDark) Color(0xFFD5E1F2) else Color(0xFFDDE7F5)

    val underDark = if (isDark) Color(0xFF536E99) else Color(0xFF6B85AE)
    val underLit = if (isDark) Color(0xFFA7BCDC) else Color(0xFFBBD0E8)

    val troughDeep = if (isDark) Color(0xFF0E1D3F) else Color(0xFF152952)
    val troughMid = if (isDark) Color(0xFF1C3566) else Color(0xFF254178)
    val troughRim = if (isDark) Color(0xFF2A4A88) else Color(0xFF36599C)

    val edgeDark = if (isDark) Color(0xFF6B84AC) else Color(0xFF7E97BE)
    val edgeLit = if (isDark) Color(0xFFD2DFEF) else Color(0xFFE3ECF8)

    val hotGold = Color(0xFFFFD166)
    val hotCore = Color(0xFFFFF7DC)

    val path = scratch.path
    val creasePath = scratch.creasePath
    val rimWidth = (radiusPx * 0.022f).coerceIn(0.6f, 1.4f)

    // Compute draw order for left (0) vs right (1) wing based on depth when rolled
    val leftDepth = rz[dCornerCtrl[0]] + rz[iLR]
    val rightDepth = rz[dCornerCtrl[1]] + rz[iRR]
    val firstSide = if (leftDepth <= rightDepth) 0 else 1
    val secondSide = 1 - firstSide

    // Draw a smooth rounded base wing deck path for a given side (top or bottom layer)
    fun buildBaseWingPath(target: Path, sIdx: Int, top: Boolean) {
        val nose = if (top) iNoseTop else iNoseBot
        val rRear = if (top) (if (sIdx == 0) iLR else iRR) else (if (sIdx == 0) iLRb else iRRb)
        val leadT = if (top) dLeadTan[sIdx] else dLeadTanB[sIdx]
        val cCtrl = if (top) dCornerCtrl[sIdx] else dCornerCtrlB[sIdx]
        val cIn = if (top) dCornerIn[sIdx] else dCornerInB[sIdx]
        target.reset()
        target.moveTo(sx[nose], sy[nose])
        target.lineTo(sx[leadT], sy[leadT])
        target.quadraticTo(sx[cCtrl], sy[cCtrl], sx[cIn], sy[cIn])
        target.lineTo(sx[rRear], sy[rRear])
        target.close()
    }

    // Draw thick beveled rear/leading ceramic edge walls for a wing side
    fun drawWingThicknessEdges(sIdx: Int) {
        val rRear = if (sIdx == 0) iLR else iRR
        val rRearB = if (sIdx == 0) iLRb else iRRb
        val edgeColor = lerp(
            if (sIdx == 0) edgeDark else edgeLit,
            hotGold,
            glow * 0.14f
        ).copy(alpha = alpha)
        val edgeLight = lerp(edgeLit, Color.White, 0.35f).copy(alpha = alpha * 0.90f)

        // Trailing edge wall (M-wing rear face)
        path.reset()
        path.moveTo(sx[rRear], sy[rRear])
        path.lineTo(sx[dCornerIn[sIdx]], sy[dCornerIn[sIdx]])
        path.quadraticTo(sx[dCornerCtrl[sIdx]], sy[dCornerCtrl[sIdx]], sx[dLeadTan[sIdx]], sy[dLeadTan[sIdx]])
        path.lineTo(sx[dLeadTanB[sIdx]], sy[dLeadTanB[sIdx]])
        path.quadraticTo(sx[dCornerCtrlB[sIdx]], sy[dCornerCtrlB[sIdx]], sx[dCornerInB[sIdx]], sy[dCornerInB[sIdx]])
        path.lineTo(sx[rRearB], sy[rRearB])
        path.close()
        val eBrush = safeLinearGradient(
            start = scratch.pt(rRear),
            end = scratch.pt(dCornerCtrl[sIdx]),
            colors = listOf(edgeLight, edgeColor)
        )
        if (eBrush != null) {
            drawPath(path = path, brush = eBrush)
        } else {
            drawPath(path = path, color = edgeColor)
        }

        // Subtle outer leading edge ceramic wall
        path.reset()
        path.moveTo(sx[iNoseTop], sy[iNoseTop])
        path.lineTo(sx[dLeadTan[sIdx]], sy[dLeadTan[sIdx]])
        path.lineTo(sx[dLeadTanB[sIdx]], sy[dLeadTanB[sIdx]])
        path.lineTo(sx[iNoseBot], sy[iNoseBot])
        path.close()
        drawPath(path = path, color = lerp(edgeColor, whiteMid, 0.30f).copy(alpha = alpha))
    }

    // Draw outer sculpted underside of V-keel
    fun drawKeelOuterWall(sIdx: Int) {
        val rRearB = if (sIdx == 0) iLRb else iRRb
        val (lit, spec) = shadeFactor(iNoseBot, iKbb, rRearB)
        var col = lerp(underDark, underLit, lit)
        col = lerp(col, Color(0xFFCCE6FA), (spec * 0.35f).coerceIn(0f, 0.42f))
        if (sIdx == 1) {
            // Subtle cool cyan studio bounce seen on right outer keel wall of reference photo
            col = lerp(col, Color(0xFF9ACCE8), 0.22f)
        }
        col = lerp(col, hotGold, glow * 0.14f)
        path.reset()
        path.moveTo(sx[iNoseBot], sy[iNoseBot])
        path.lineTo(sx[rRearB], sy[rRearB])
        path.lineTo(sx[iKbb], sy[iKbb])
        path.close()
        val kBrush = safeLinearGradient(
            start = scratch.pt(iNoseBot),
            end = scratch.pt(iKbb),
            colors = listOf(lerp(col, whiteLit, 0.22f).copy(alpha = alpha), col.copy(alpha = alpha))
        )
        if (kBrush != null) {
            drawPath(path = path, brush = kBrush)
        } else {
            drawPath(path = path, color = col.copy(alpha = alpha))
        }
    }

    // Draw rear M-shaped cross-section cap on the keel bottom
    fun drawRearKeelCap() {
        val mCol = lerp(edgeDark, edgeLit, 0.65f)
        for (sIdx in 0..1) {
            val rRear = if (sIdx == 0) iLR else iRR
            val rRearB = if (sIdx == 0) iLRb else iRRb
            val kb = if (sIdx == 0) iKbl else iKbr
            path.reset()
            path.moveTo(sx[rRear], sy[rRear])
            path.lineTo(sx[kb], sy[kb])
            path.lineTo(sx[iKbb], sy[iKbb])
            path.lineTo(sx[rRearB], sy[rRearB])
            path.close()
            drawPath(path = path, color = lerp(mCol, hotGold, glow * 0.18f).copy(alpha = alpha))
        }
        // Bright sapphire bottom keel notch tip & luminous bright-blue inner V-rim outline
        path.reset()
        path.moveTo(sx[iKbl], sy[iKbl])
        path.lineTo(sx[iKbr], sy[iKbr])
        path.lineTo(sx[iKbb], sy[iKbb])
        path.close()
        drawPath(
            path = path,
            color = lerp(Color(0xFF4C8BE8), hotGold, glow * 0.85f).copy(alpha = alpha)
        )
        val notchStrokeColor = lerp(
            if (isDark) Color(0xFF56B4FF) else Color(0xFF2B7FFF),
            hotGold,
            glow
        ).copy(alpha = alpha * (if (isDark) 0.90f else 0.85f))
        creasePath.reset()
        creasePath.moveTo(sx[iLR], sy[iLR])
        creasePath.lineTo(sx[iKbl], sy[iKbl])
        creasePath.lineTo(sx[iKbb], sy[iKbb])
        creasePath.lineTo(sx[iKbr], sy[iKbr])
        creasePath.lineTo(sx[iRR], sy[iRR])
        drawPath(
            path = creasePath,
            color = notchStrokeColor,
            style = scratch.keelNotchStroke
        )
    }

    // Draw deep velvety dark-navy inner V-trough walls
    fun drawVTroughInner() {
        val nose = iNoseTop
        for (sIdx in 0..1) {
            val rRear = if (sIdx == 0) iLR else iRR
            val kb = if (sIdx == 0) iKbl else iKbr
            val (lit, _) = shadeFactor(nose, rRear, kb)
            val wallDark = lerp(troughDeep, hotGold, glow * 0.24f)
            val wallLit = lerp(if (sIdx == 0) troughMid else troughRim, hotGold, glow * 0.34f)
            val col = lerp(wallDark, wallLit, lit * 0.72f)
            path.reset()
            path.moveTo(sx[nose], sy[nose])
            path.lineTo(sx[rRear], sy[rRear])
            path.lineTo(sx[kb], sy[kb])
            path.lineTo(sx[iKeelFloorRear], sy[iKeelFloorRear])
            path.lineTo(sx[iNoseKeel], sy[iNoseKeel])
            path.close()
            val vBrush = safeLinearGradient(
                start = scratch.pt(rRear),
                end = scratch.pt(kb),
                colors = listOf(col.copy(alpha = alpha), troughDeep.copy(alpha = alpha))
            )
            if (vBrush != null) {
                drawPath(path = path, brush = vBrush)
            } else {
                drawPath(path = path, color = col.copy(alpha = alpha))
            }
        }
        // Dark crisp inner trough crease seam separating left & right blue rails cleanly
        path.reset()
        path.moveTo(sx[iNoseKeel], sy[iNoseKeel])
        path.lineTo(sx[iKbl], sy[iKbl])
        path.lineTo(sx[iKbr], sy[iKbr])
        path.lineTo(sx[iNoseKeelDeep], sy[iNoseKeelDeep])
        path.close()
        drawPath(path = path, color = Color(0xFF071128).copy(alpha = alpha * 0.96f))

        // Luminous bright-blue inner crease outline running down the center recessed V-trough
        val seamStart = scratch.pt(iNoseKeel)
        val seamEnd = scratch.pt(iKeelFloorRear)
        val cSeamBlue = lerp(if (isDark) Color(0xFF3FA9FF) else Color(0xFF2563EB), hotGold, glow)
        val cSeamCyan = lerp(if (isDark) Color(0xFF8EE1FF) else Color(0xFF4FB8FF), hotCore, glow)
        val seamBrush = safeLinearGradientStops(
            start = seamStart,
            end = seamEnd,
            0.00f to cSeamBlue.copy(alpha = alpha * 0.35f),
            0.26f to cSeamCyan.copy(alpha = alpha * 0.88f),
            0.70f to cSeamBlue.copy(alpha = alpha * 0.92f),
            1.00f to cSeamCyan.copy(alpha = alpha * 0.96f)
        )
        val seamW = (radiusPx * 0.026f).coerceIn(0.75f, 1.45f)
        if (seamBrush != null) {
            drawLine(brush = seamBrush, start = seamStart, end = seamEnd, strokeWidth = seamW, cap = StrokeCap.Round)
        } else {
            drawLine(color = cSeamCyan.copy(alpha = alpha * 0.85f), start = seamStart, end = seamEnd, strokeWidth = seamW, cap = StrokeCap.Round)
        }
        // Subtle twin bright-blue edge strokes outlining the inner V-trough canyon mouth
        val innerRimColor = cSeamCyan.copy(alpha = alpha * (if (isDark) 0.56f else 0.50f))
        val innerRimW = (radiusPx * 0.018f).coerceIn(0.55f, 1.0f)
        drawLine(color = innerRimColor, start = scratch.pt(iLR), end = scratch.pt(iKbl), strokeWidth = innerRimW, cap = StrokeCap.Round)
        drawLine(color = innerRimColor, start = scratch.pt(iRR), end = scratch.pt(iKbr), strokeWidth = innerRimW, cap = StrokeCap.Round)
    }

    // Draw ONE wing's smooth satin steel-blue inner deck + fine brushed sheen lines
    fun drawSteelBlueDeck(sIdx: Int) {
        val rRear = if (sIdx == 0) iLR else iRR
        buildBaseWingPath(path, sIdx, top = true)
        val (lit, spec) = shadeFactor(iNoseTop, rRear, dCornerIn[sIdx])
        val baseLit = lerp(lerp(deckMid, deckLit, lit), Color.White, (spec * 0.25f).coerceIn(0f, 0.30f))
        val baseShade = lerp(deckDark, deckMid, lit * 0.45f)
        val dBrush = safeLinearGradient(
            start = scratch.pt(dCornerIn[sIdx]),
            end = scratch.pt(rRear),
            colors = listOf(
                lerp(baseLit, hotGold, glow * 0.14f).copy(alpha = alpha),
                lerp(baseShade, hotGold, glow * 0.18f).copy(alpha = alpha)
            )
        )
        if (dBrush != null) {
            drawPath(path = path, brush = dBrush)
        } else {
            drawPath(path = path, color = baseLit.copy(alpha = alpha))
        }

        // Ultra-subtle longitudinal brushed metal grain across the exposed steel-blue deck
        val grainW = (radiusPx * 0.014f).coerceIn(0.4f, 0.85f)
        val gLight = Color.White.copy(alpha = alpha * (if (isDark) 0.18f else 0.24f))
        val gCool = (if (isDark) Color(0xFF5673A3) else Color(0xFF6B85B0)).copy(alpha = alpha * 0.16f)
        drawLine(gLight, scratch.pt(brA0[sIdx]), scratch.pt(brA1[sIdx]), strokeWidth = grainW, cap = StrokeCap.Round)
        drawLine(gCool, scratch.pt(brB0[sIdx]), scratch.pt(brB1[sIdx]), strokeWidth = grainW * 1.1f, cap = StrokeCap.Round)
        drawLine(gLight, scratch.pt(brC0[sIdx]), scratch.pt(brC1[sIdx]), strokeWidth = grainW * 0.85f, cap = StrokeCap.Round)

        // Subtle crisp outer deck rim accent in Light mode
        if (!isDark) {
            drawLine(
                color = Color(0xFF6B86AE).copy(alpha = alpha * 0.40f),
                start = scratch.pt(rRear),
                end = scratch.pt(dCornerIn[sIdx]),
                strokeWidth = rimWidth * 0.72f,
                cap = StrokeCap.Round
            )
        }
    }

    // Draw ONE wing's seamless matte-ceramic pearl-white outer folded flap
    // (runs PURE WHITE all the way to the nose tip, curved mid-upper shoulder fold!)
    fun drawWhiteUpperFlap(sIdx: Int) {
        val sign = if (sIdx == 0) -1f else 1f
        val (lit, spec) = shadeFactor(iNoseTop, fLeadTan[sIdx], fRearIn[sIdx])

        // 1. Soft stepped drop shadow resting directly beneath the curved inner white fold edge
        creasePath.reset()
        creasePath.moveTo(sx[shRearIn[sIdx]], sy[shRearIn[sIdx]])
        creasePath.lineTo(sx[shDiagMid[sIdx]], sy[shDiagMid[sIdx]])
        creasePath.quadraticTo(
            sx[shElbowCtrl[sIdx]], sy[shElbowCtrl[sIdx]],
            sx[shUpperTan[sIdx]], sy[shUpperTan[sIdx]]
        )
        creasePath.lineTo(sx[shTopRidge[sIdx]], sy[shTopRidge[sIdx]])
        drawPath(
            path = creasePath,
            color = (if (isDark) Color(0xFF20345B) else Color(0xFF476391)).copy(alpha = alpha * 0.46f),
            style = scratch.flapShadowStroke
        )

        // 2. Main seamless matte-ceramic white rounded-triangle wing panel (3 razor-straight sides!)
        path.reset()
        path.moveTo(sx[iNoseTop], sy[iNoseTop])
        // Corner 1: soft rounded nose apex flanking the bright-blue ridge
        path.quadraticTo(
            sx[fTopRoundCtrl[sIdx]], sy[fTopRoundCtrl[sIdx]],
            sx[fTopRidge[sIdx]], sy[fTopRidge[sIdx]]
        )
        // Side 1 (front-inner): razor-straight edge running beside the bright-blue ridge down to mid-wing
        path.lineTo(sx[fUpperTan[sIdx]], sy[fUpperTan[sIdx]])
        // Corner 2: single softly rounded mid-inner triangle corner
        path.quadraticTo(
            sx[fElbowCtrl[sIdx]], sy[fElbowCtrl[sIdx]],
            sx[fDiagMid[sIdx]], sy[fDiagMid[sIdx]]
        )
        // Side 2 (rear-inner): razor-straight diagonal crease across the satin steel-blue deck
        path.lineTo(sx[fRearIn[sIdx]], sy[fRearIn[sIdx]])
        // Corner 3: single pillowy rounded outer rear wingtip corner (C1-tangent to diagonal & leading edge)
        path.cubicTo(
            sx[fTipBottom[sIdx]], sy[fTipBottom[sIdx]],
            sx[fTipCtrl[sIdx]], sy[fTipCtrl[sIdx]],
            sx[fLeadTan[sIdx]], sy[fLeadTan[sIdx]]
        )
        // Side 3 (outer): razor-straight aerodynamic leading edge all the way back to the nose tip
        path.lineTo(sx[iNoseTop], sy[iNoseTop])
        path.close()

        val wBright = lerp(lerp(whiteMid, whiteLit, (0.55f + lit * 0.45f).coerceIn(0f, 1f)), hotCore, glow * 0.14f)
        val wShade = lerp(whiteShade, whiteMid, lit * 0.45f)
        val flapBrush = safeLinearGradient(
            start = scratch.pt(iNoseTop),
            end = scratch.pt(fTipBottom[sIdx]),
            colors = listOf(wBright.copy(alpha = alpha), lerp(wShade, hotGold, glow * 0.08f).copy(alpha = alpha))
        )
        if (flapBrush != null) {
            drawPath(path = path, brush = flapBrush)
        } else {
            drawPath(path = path, color = wBright.copy(alpha = alpha))
        }

        // Subtle crisp white bevel specular along the outer leading edge
        val sideLitColor = lerp(whiteLit, Color.White, (spec * 0.4f).coerceIn(0f, 0.5f))
        drawLine(
            color = sideLitColor.copy(alpha = alpha * (if (sIdx == 0) 0.72f else 0.56f)),
            start = scratch.pt(iNoseTop),
            end = scratch.pt(fLeadTan[sIdx]),
            strokeWidth = (radiusPx * 0.020f).coerceIn(0.55f, 1.15f),
            cap = StrokeCap.Round
        )

        // Crisp curved inner bevel rim & subtle cool thickness shadow along the folded flap boundary
        creasePath.reset()
        creasePath.moveTo(sx[fRearIn[sIdx]], sy[fRearIn[sIdx]])
        creasePath.lineTo(sx[fDiagMid[sIdx]], sy[fDiagMid[sIdx]])
        creasePath.quadraticTo(
            sx[fElbowCtrl[sIdx]], sy[fElbowCtrl[sIdx]],
            sx[fUpperTan[sIdx]], sy[fUpperTan[sIdx]]
        )
        drawPath(
            path = creasePath,
            color = (if (isDark) Color(0xFF425B87) else Color(0xFF607AA6)).copy(alpha = alpha * 0.48f),
            style = scratch.flapBevelStroke
        )
        // Bright top lip highlight along the single rounded outer rear wingtip corner
        val lobeColor = (if (isDark) Color(0xFFB7CAE4) else Color(0xFF708BB5)).copy(alpha = alpha * (if (isDark) 0.36f else 0.52f))
        creasePath.reset()
        creasePath.moveTo(sx[fRearIn[sIdx]], sy[fRearIn[sIdx]])
        creasePath.cubicTo(
            sx[fTipBottom[sIdx]], sy[fTipBottom[sIdx]],
            sx[fTipCtrl[sIdx]], sy[fTipCtrl[sIdx]],
            sx[fLeadTan[sIdx]], sy[fLeadTan[sIdx]]
        )
        drawPath(
            path = creasePath,
            color = lobeColor,
            style = scratch.flapLobeStroke
        )
        // Subtle directional glint on the raised white flap bevel
        if (sign > 0f && !isDark) {
            drawLine(
                color = Color.White.copy(alpha = alpha * 0.65f),
                start = scratch.pt(fDiagMid[sIdx]),
                end = scratch.pt(fUpperTan[sIdx]),
                strokeWidth = (radiusPx * 0.014f).coerceIn(0.4f, 0.8f),
                cap = StrokeCap.Round
            )
        }
    }

    // Draw twin converging bright cobalt-to-cyan anodized brushed metallic ridge rails
    fun drawTwinBrushedRidges() {
        val pipeW = (radiusPx * 0.068f).coerceIn(1.5f, 3.2f)
        val brushedThinW = (pipeW * 0.26f).coerceIn(0.48f, 0.96f)
        val brushedFineW = (pipeW * 0.16f).coerceIn(0.35f, 0.70f)

        val cTroughBevel = lerp(if (isDark) Color(0xFF0A1F52) else Color(0xFF102A68), Color(0xFF7C2D12), glow)
        val cDeepBlue = lerp(if (isDark) Color(0xFF1643B8) else Color(0xFF143FB0), Color(0xFFC2410C), glow)
        val cVividBlue = lerp(if (isDark) Color(0xFF2589FF) else Color(0xFF2563EB), hotGold, glow)
        val cBrightCyan = lerp(if (isDark) Color(0xFF5CC8FF) else Color(0xFF3FA9F5), Color(0xFFFEF08A), glow)
        val cIceGlint = lerp(if (isDark) Color(0xFFE0F2FE) else Color(0xFFBAE6FD), hotCore, glow)

        for (sIdx in 0..1) {
            val pTip = scratch.pt(rTipIdx[sIdx])
            val pRear = scratch.pt(rRearIdx[sIdx])
            val dx = pRear.x - pTip.x
            val dy = pRear.y - pTip.y
            val distSq = dx * dx + dy * dy
            if (distSq < 0.64f) continue
            val len = sqrt(distSq)
            var nxOut = -dy / len
            var nyOut = dx / len
            val oppRear = scratch.pt(rRearIdx[1 - sIdx])
            if ((pRear.x - oppRear.x) * nxOut + (pRear.y - oppRear.y) * nyOut < 0f) {
                nxOut = -nxOut
                nyOut = -nyOut
            }
            val tipHalfW = pipeW * 0.20f
            val rearHalfW = pipeW * 0.52f
            val offTipInX = -nxOut * tipHalfW * 0.7f
            val offTipInY = -nyOut * tipHalfW * 0.7f
            val offRearInX = -nxOut * rearHalfW * 0.9f
            val offRearInY = -nyOut * rearHalfW * 0.9f
            val offTipOutX = nxOut * tipHalfW
            val offTipOutY = nyOut * tipHalfW
            val offRearOutX = nxOut * rearHalfW
            val offRearOutY = nyOut * rearHalfW
            val offCenterTipX = nxOut * tipHalfW * 0.22f
            val offCenterTipY = nyOut * tipHalfW * 0.22f
            val offCenterX = nxOut * rearHalfW * 0.16f
            val offCenterY = nyOut * rearHalfW * 0.16f

            // (a) Tapered deep sapphire bevel base separating the twin rails down to the sharp nose apex
            path.reset()
            path.moveTo(pTip.x + offTipInX * 1.35f, pTip.y + offTipInY * 1.35f)
            path.lineTo(pTip.x + offTipOutX * 1.1f, pTip.y + offTipOutY * 1.1f)
            path.lineTo(pRear.x + offRearOutX * 1.05f, pRear.y + offRearOutY * 1.05f)
            path.lineTo(pRear.x + offRearInX * 1.35f, pRear.y + offRearInY * 1.35f)
            path.close()
            drawPath(path = path, color = cTroughBevel.copy(alpha = alpha * 0.92f))

            // (b) Tapered anodized bright-blue brushed metallic main rail body (narrower at nose, wider at rear)
            path.reset()
            path.moveTo(pTip.x + offTipInX, pTip.y + offTipInY)
            path.lineTo(pTip.x + offTipOutX, pTip.y + offTipOutY)
            path.lineTo(pRear.x + offRearOutX, pRear.y + offRearOutY)
            path.lineTo(pRear.x + offRearInX, pRear.y + offRearInY)
            path.close()
            val mainBrush = safeLinearGradientStops(
                start = pTip,
                end = pRear,
                0.00f to cDeepBlue.copy(alpha = alpha * 0.92f),
                0.18f to cVividBlue.copy(alpha = alpha),
                0.42f to cBrightCyan.copy(alpha = alpha),
                0.62f to cVividBlue.copy(alpha = alpha),
                0.84f to cBrightCyan.copy(alpha = alpha * (0.94f + glow * 0.06f)),
                1.00f to cDeepBlue.copy(alpha = alpha * 0.96f)
            )
            if (mainBrush != null) {
                drawPath(path = path, brush = mainBrush)
            } else {
                drawPath(path = path, color = cVividBlue.copy(alpha = alpha))
            }

            // (c) Primary ice-cyan longitudinal brushed sheen streak (亮蓝色拉丝主纹) converging toward nose
            val sStart = Offset(pTip.x + offCenterTipX, pTip.y + offCenterTipY)
            val sEnd = Offset(pRear.x + offCenterX, pRear.y + offCenterY)
            val streakBrush = safeLinearGradientStops(
                start = sStart,
                end = sEnd,
                0.00f to Color.Transparent,
                0.14f to cIceGlint.copy(alpha = alpha * 0.72f),
                0.38f to cBrightCyan.copy(alpha = alpha * 0.90f),
                0.58f to cIceGlint.copy(alpha = alpha * (0.92f + glow * 0.08f)),
                0.80f to cBrightCyan.copy(alpha = alpha * 0.64f),
                0.94f to Color.White.copy(alpha = alpha * (0.86f + glow * 0.14f)),
                1.00f to Color.Transparent
            )
            if (streakBrush != null) {
                drawLine(brush = streakBrush, start = sStart, end = sEnd, strokeWidth = brushedThinW, cap = StrokeCap.Round)
            }

            // (d) Outer fine brushed metal grain line (拉丝细丝纹) converging cleanly into nose tip
            val gStart = Offset(pTip.x + offTipOutX * 0.75f, pTip.y + offTipOutY * 0.75f)
            val gEnd = Offset(pRear.x + offRearOutX * 0.65f, pRear.y + offRearOutY * 0.65f)
            val grainBrush = safeLinearGradientStops(
                start = gStart,
                end = gEnd,
                0.00f to cDeepBlue.copy(alpha = alpha * 0.35f),
                0.28f to cIceGlint.copy(alpha = alpha * 0.58f),
                0.50f to cDeepBlue.copy(alpha = alpha * 0.40f),
                0.76f to cIceGlint.copy(alpha = alpha * 0.72f),
                1.00f to cBrightCyan.copy(alpha = alpha * 0.30f)
            )
            if (grainBrush != null) {
                drawLine(brush = grainBrush, start = gStart, end = gEnd, strokeWidth = brushedFineW, cap = StrokeCap.Round)
            }

            // (e) Inner royal-blue micro-groove separating brushed strands
            drawLine(
                color = cDeepBlue.copy(alpha = alpha * 0.48f),
                start = Offset(pTip.x + offTipInX * 0.55f, pTip.y + offTipInY * 0.55f),
                end = Offset(pRear.x + offRearInX * 0.55f, pRear.y + offRearInY * 0.55f),
                strokeWidth = brushedFineW * 0.8f,
                cap = StrokeCap.Round
            )

            // (f) Sharp rear specular metallic dot echoing the reference photo highlight
            val isRight = sIdx == 1
            val glintStart = Offset(
                pTip.x + dx * (if (isRight) 0.76f else 0.66f) + offCenterX,
                pTip.y + dy * (if (isRight) 0.76f else 0.66f) + offCenterY
            )
            val glintEnd = Offset(
                pTip.x + dx * (if (isRight) 0.90f else 0.79f) + offCenterX,
                pTip.y + dy * (if (isRight) 0.90f else 0.79f) + offCenterY
            )
            drawLine(
                color = Color.White.copy(alpha = alpha * (if (isRight) 0.92f else 0.64f)),
                start = glintStart,
                end = glintEnd,
                strokeWidth = (brushedThinW * 1.18f).coerceIn(0.6f, 1.4f),
                cap = StrokeCap.Round
            )
        }
    }

    // --- Compose painter's back-to-front draw sequence ---
    if (isDorsalFacing) {
        // 1. Back wing thickness + keel outer underside walls
        drawKeelOuterWall(firstSide)
        drawKeelOuterWall(secondSide)
        drawWingThicknessEdges(firstSide)
        drawWingThicknessEdges(secondSide)

        // 2. Far wing satin steel-blue deck & seamless pure-white outer flap
        drawSteelBlueDeck(firstSide)
        drawWhiteUpperFlap(firstSide)

        // 3. Deep velvety dark-navy central V-trough recessed cleanly between the two wings
        drawVTroughInner()

        // 4. Near wing satin steel-blue deck & seamless pure-white outer flap
        drawSteelBlueDeck(secondSide)
        drawWhiteUpperFlap(secondSide)

        // 5. Rear M-shaped keel thickness cap
        drawRearKeelCap()

        // 6. Twin razor-parallel bright-blue brushed metallic ridge rails on top
        drawTwinBrushedRidges()
    } else {
        // Inverted / rolled upside-down view during the 360° rocket-morph spin
        for (sIdx in listOf(firstSide, secondSide)) {
            buildBaseWingPath(path, sIdx, top = false)
            val rRearB = if (sIdx == 0) iLRb else iRRb
            val (lit, _) = shadeFactor(iNoseBot, rRearB, dCornerInB[sIdx])
            val uCol = lerp(underDark, underLit, lit)
            drawPath(path = path, color = lerp(uCol, hotGold, glow * 0.14f).copy(alpha = alpha))
        }
        drawKeelOuterWall(firstSide)
        drawKeelOuterWall(secondSide)
        val spineColor = lerp(if (isDark) Color(0xFF60A5FA) else Color(0xFF2563EB), hotGold, glow)
        drawLine(
            color = spineColor.copy(alpha = alpha * (0.72f + glow * 0.25f)),
            start = scratch.pt(iNoseBot),
            end = scratch.pt(iKbb),
            strokeWidth = (radiusPx * 0.044f).coerceIn(0.9f, 2.0f),
            cap = StrokeCap.Round
        )
    }
}
