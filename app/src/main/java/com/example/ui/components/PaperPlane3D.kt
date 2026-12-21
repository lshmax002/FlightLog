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
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Material classes matching the matte-ceramic 3D paper airplane launcher icons.
 */
private const val MAT_WING_TOP = 0      // Raised matte-white folded upper wing flap
private const val MAT_DECK = 1          // Smooth steel-blue inner wing deck beneath the flap
private const val MAT_WING_UNDER = 2    // Underside ceramic plate (visible when rolled/inverted)
private const val MAT_KEEL_INNER = 3    // Deep velvety-navy inner V-trough wall
private const val MAT_KEEL_OUTER = 4    // Sculpted metallic outer underside of the V-keel
private const val MAT_EDGE = 5          // Thick beveled ceramic paper edge & rear M-cap
private const val MAT_BLUE_TRIM = 6     // Glossy azure-cobalt piping along V-trough ridges & keel
private const val MAT_FLAP_SHADOW = 7   // Soft stepped shadow rim beneath curved folded flap

private const val MAX_VERTS = 72
private const val MAX_FACES = 88

/**
 * Reusable zero-allocation scratch buffer for real-time 120 FPS solid 3D paper airplane rendering.
 */
class PaperPlane3DScratch {
    // Local 3D coordinates before rotation
    val lx = FloatArray(MAX_VERTS)
    val ly = FloatArray(MAX_VERTS)
    val lz = FloatArray(MAX_VERTS)
    // Rotated world coordinates
    val rx = FloatArray(MAX_VERTS)
    val ry = FloatArray(MAX_VERTS)
    val rz = FloatArray(MAX_VERTS)
    // Projected 2D screen coordinates
    val sx = FloatArray(MAX_VERTS)
    val sy = FloatArray(MAX_VERTS)
    // Dynamic triangle/quad face table (3 or 4 vertex indices)
    val fa = IntArray(MAX_FACES)
    val fb = IntArray(MAX_FACES)
    val fc = IntArray(MAX_FACES)
    val fd = IntArray(MAX_FACES) // -1 for triangle
    val fMat = IntArray(MAX_FACES)
    val fBias = FloatArray(MAX_FACES)
    val fFlipZ = BooleanArray(MAX_FACES) // true = cull when facing away (solid closed shell)
    val fDepth = FloatArray(MAX_FACES)
    val fOrder = IntArray(MAX_FACES)
    val path = Path()
    val creasePath = Path()
    var vertCount = 0
    var faceCount = 0

    fun reset() {
        vertCount = 0
        faceCount = 0
    }

    fun v(x: Float, y: Float, z: Float): Int {
        val i = vertCount++
        lx[i] = x
        ly[i] = y
        lz[i] = z
        return i
    }

    fun tri(a: Int, b: Int, c: Int, mat: Int, bias: Float = 0f, cullBack: Boolean = false) {
        val i = faceCount++
        fa[i] = a
        fb[i] = b
        fc[i] = c
        fd[i] = -1
        fMat[i] = mat
        fBias[i] = bias
        fFlipZ[i] = cullBack
    }

    fun quad(a: Int, b: Int, c: Int, d: Int, mat: Int, bias: Float = 0f, cullBack: Boolean = false) {
        val i = faceCount++
        fa[i] = a
        fb[i] = b
        fc[i] = c
        fd[i] = d
        fMat[i] = mat
        fBias[i] = bias
        fFlipZ[i] = cullBack
    }
}

// Normalized studio key light (upper-left-front) & cool sky rim bounce (right-front)
private const val KEY_LX = -0.56f
private const val KEY_LY = 0.54f
private const val KEY_LZ = 0.63f

private const val RIM_LX = 0.70f
private const val RIM_LY = -0.22f
private const val RIM_LZ = 0.68f

private val KEY_H_LEN = sqrt(KEY_LX * KEY_LX + KEY_LY * KEY_LY + (KEY_LZ + 1f) * (KEY_LZ + 1f))
private val KEY_HX = KEY_LX / KEY_H_LEN
private val KEY_HY = KEY_LY / KEY_H_LEN
private val KEY_HZ = (KEY_LZ + 1f) / KEY_H_LEN

/**
 * Renders a sculpted, thick, beveled 3D matte-ceramic paper airplane closely faithful to
 * `img_launcher_male_dark.png` & `img_launcher_male_light.png`:
 *  - Sleek, elongated narrow dart proportions matching the launcher icons
 *  - Deep velvety-navy V-trough central keel with M-shaped solid rear thickness
 *  - Twin glossy cobalt-sky rounded ridge spines & specular white rim highlights
 *  - Smooth steel-blue inner wing decks
 *  - Raised matte-white folded upper flaps with softly rounded outer trailing corners
 *  - Real 3D rotation, back-face culling, painter depth sorting, and wing-folding rocket morph
 *
 * @param headingDeg Clockwise rotation in screen plane from straight UP (0° = UP, +48° = upper-right).
 * @param bankDeg Axial roll around the nose-to-tail axis (negative tilts LEFT, positive tilts RIGHT).
 * @param pitchDeg Nose tilt toward (+)/away (-) from viewer (negative pitches tail closer to show V-trough).
 * @param wingFold 0f = open iconic paper airplane, 1f = sleek folded cone ready to morph into rocket.
 * @param energyGlow 0f..1f luminous ignition energy creeping along the blue ridge spines & seams.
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

    // Sleek elongated silhouette with a deeply carved V-trough keel matching the launcher icons
    val sTip = 1f + (0.22f - 1f) * f
    val sRidge = 1f + (0.48f - 1f) * f
    val keelZ = -0.82f + (-0.42f - (-0.82f)) * f
    val noseY = 1.72f + (1.78f - 1.72f) * f
    val tailY = -0.82f + (-0.80f - (-0.82f)) * f
    val thick = 0.052f

    val xTip = 0.60f * sTip
    val xRidge = 0.094f * sRidge
    val xKeelHalf = 0.017f * sRidge
    val keelRearY = tailY + (0.14f + (0.04f - 0.14f) * f) // Slightly tucked forward like real folded paper

    scratch.reset()

    // Core spine vertices (long needle nose, tightly pinched deep V-trough)
    val iNoseTop = scratch.v(0f, noseY, 0.068f)
    val iNoseBot = scratch.v(0f, noseY - 0.05f, 0.018f)
    val iNoseKeel = scratch.v(0f, noseY - 0.22f, -0.004f)
    val iNoseKeelDeep = scratch.v(0f, noseY - 0.22f, -0.016f)

    val iLR = scratch.v(-xRidge, tailY + 0.06f, 0.112f)
    val iRR = scratch.v(xRidge, tailY + 0.06f, 0.112f)
    val iKbl = scratch.v(-xKeelHalf, keelRearY, keelZ)
    val iKbr = scratch.v(xKeelHalf, keelRearY, keelZ)
    val iKbb = scratch.v(0f, keelRearY - 0.016f, keelZ - thick * 0.85f)
    val iLRb = scratch.v(-xRidge - 0.022f, tailY + 0.054f, 0.112f - thick)
    val iRRb = scratch.v(xRidge + 0.022f, tailY + 0.054f, 0.112f - thick)

    // 1. Deep shadowed V-trough INNER walls
    scratch.tri(iNoseTop, iLR, iKbl, MAT_KEEL_INNER, bias = -0.003f, cullBack = false)
    scratch.tri(iNoseTop, iKbl, iNoseKeel, MAT_KEEL_INNER, bias = -0.003f, cullBack = false)
    scratch.tri(iNoseTop, iKbr, iRR, MAT_KEEL_INNER, bias = -0.003f, cullBack = false)
    scratch.tri(iNoseTop, iNoseKeel, iKbr, MAT_KEEL_INNER, bias = -0.003f, cullBack = false)
    // Inner V-trough bottom blue seam
    scratch.quad(iNoseKeel, iKbl, iKbr, iNoseKeelDeep, MAT_BLUE_TRIM, bias = 0.002f, cullBack = false)

    // 2. Outer underside of the V-keel (smooth metallic silver-blue!)
    scratch.tri(iNoseBot, iKbb, iLRb, MAT_KEEL_OUTER, bias = -0.001f, cullBack = false)
    scratch.tri(iNoseBot, iRRb, iKbb, MAT_KEEL_OUTER, bias = -0.001f, cullBack = false)
    // Solid rounded keel spine bottom bevel
    scratch.quad(iNoseKeel, iNoseBot, iKbb, iKbl, MAT_KEEL_OUTER, bias = -0.001f, cullBack = false)
    scratch.quad(iNoseKeel, iKbr, iKbb, iNoseBot, MAT_KEEL_OUTER, bias = -0.001f, cullBack = false)

    // Save flap curve vertex indices so we can paint crisp anti-aliased overlap shadows & blue piping!
    val flapEdgeStart = IntArray(2)
    val flapCurve = Array(2) { IntArray(4) }
    val ridgeTipIdx = IntArray(2)
    val ridgeRearIdx = IntArray(2)
    val cornerRearTop = Array(2) { IntArray(4) }
    val cornerRearBot = Array(2) { IntArray(4) }

    // 3. Base wing decks + undersides + rounded outer corner bevels + thick M-shaped trailing edges
    for (sIdx in 0..1) {
        val sign = if (sIdx == 0) -1f else 1f
        val rTop = if (sign < 0f) iLR else iRR
        val rBot = if (sign < 0f) iLRb else iRRb

        val tz = -0.068f
        val a0 = scratch.v(sign * xTip * 0.79f, tailY - 0.014f, tz + 0.026f)
        val a1 = scratch.v(sign * xTip * 0.91f, tailY + 0.008f, tz + 0.010f)
        val a2 = scratch.v(sign * xTip * 0.985f, tailY + 0.054f, tz + 0.002f)
        val a3 = scratch.v(sign * xTip * 0.96f, tailY + 0.138f, tz + 0.012f)
        cornerRearTop[sIdx][0] = a0; cornerRearTop[sIdx][1] = a1; cornerRearTop[sIdx][2] = a2; cornerRearTop[sIdx][3] = a3

        val b0 = scratch.v(sign * xTip * 0.984f * 0.79f, tailY - 0.003f, tz - thick + 0.026f)
        val b1 = scratch.v(sign * xTip * 0.984f * 0.91f, tailY + 0.019f, tz - thick + 0.010f)
        val b2 = scratch.v(sign * xTip * 0.984f * 0.985f, tailY + 0.065f, tz - thick + 0.002f)
        val b3 = scratch.v(sign * xTip * 0.984f * 0.96f, tailY + 0.149f, tz - thick + 0.012f)
        cornerRearBot[sIdx][0] = b0; cornerRearBot[sIdx][1] = b1; cornerRearBot[sIdx][2] = b2; cornerRearBot[sIdx][3] = b3

        if (sign < 0f) {
            // Top steel-blue inner deck (outward normal +Z)
            scratch.tri(iNoseTop, a0, rTop, MAT_DECK, bias = 0f, cullBack = true)
            scratch.tri(iNoseTop, a1, a0, MAT_DECK, bias = 0f, cullBack = true)
            scratch.tri(iNoseTop, a2, a1, MAT_DECK, bias = 0f, cullBack = true)
            scratch.tri(iNoseTop, a3, a2, MAT_DECK, bias = 0f, cullBack = true)
            // Underside plate (outward normal -Z)
            scratch.tri(iNoseBot, rBot, b0, MAT_WING_UNDER, bias = 0f, cullBack = true)
            scratch.tri(iNoseBot, b0, b1, MAT_WING_UNDER, bias = 0f, cullBack = true)
            scratch.tri(iNoseBot, b1, b2, MAT_WING_UNDER, bias = 0f, cullBack = true)
            scratch.tri(iNoseBot, b2, b3, MAT_WING_UNDER, bias = 0f, cullBack = true)
            // Thick ceramic trailing edge
            scratch.quad(a0, rTop, rBot, b0, MAT_EDGE, bias = 0.001f)
            scratch.quad(a1, a0, b0, b1, MAT_EDGE, bias = 0.001f)
            scratch.quad(a2, a1, b1, b2, MAT_EDGE, bias = 0.001f)
            scratch.quad(a3, a2, b2, b3, MAT_EDGE, bias = 0.001f)
            // Thick leading edge
            scratch.quad(iNoseTop, iNoseBot, b3, a3, MAT_EDGE, bias = 0.001f)
        } else {
            scratch.tri(iNoseTop, rTop, a0, MAT_DECK, bias = 0f, cullBack = true)
            scratch.tri(iNoseTop, a0, a1, MAT_DECK, bias = 0f, cullBack = true)
            scratch.tri(iNoseTop, a1, a2, MAT_DECK, bias = 0f, cullBack = true)
            scratch.tri(iNoseTop, a2, a3, MAT_DECK, bias = 0f, cullBack = true)
            scratch.tri(iNoseBot, b0, rBot, MAT_WING_UNDER, bias = 0f, cullBack = true)
            scratch.tri(iNoseBot, b1, b0, MAT_WING_UNDER, bias = 0f, cullBack = true)
            scratch.tri(iNoseBot, b2, b1, MAT_WING_UNDER, bias = 0f, cullBack = true)
            scratch.tri(iNoseBot, b3, b2, MAT_WING_UNDER, bias = 0f, cullBack = true)
            scratch.quad(rTop, a0, b0, rBot, MAT_EDGE, bias = 0.001f)
            scratch.quad(a0, a1, b1, b0, MAT_EDGE, bias = 0.001f)
            scratch.quad(a1, a2, b2, b1, MAT_EDGE, bias = 0.001f)
            scratch.quad(a2, a3, b3, b2, MAT_EDGE, bias = 0.001f)
            scratch.quad(iNoseTop, a3, b3, iNoseBot, MAT_EDGE, bias = 0.001f)
        }

        // 4. Layered matte-white upper folded wing flap (clearly raised over the steel-blue inner deck!)
        val zLift = 0.036f
        val fNose = scratch.v(sign * (0.042f + (0.016f - 0.042f) * f), noseY - 0.28f, 0.072f + zLift)
        val fInM2 = scratch.v(sign * (0.200f * sTip), tailY + (noseY - tailY) * 0.56f, 0.056f + zLift)
        val fInM1 = scratch.v(sign * (0.290f * sTip), tailY + (noseY - tailY) * 0.29f, 0.032f + zLift)
        val fInR = scratch.v(sign * (0.338f * sTip), tailY + 0.050f, 0.012f + zLift)
        val fy = tailY + 0.020f
        val fz = tz + zLift + 0.006f
        val fa0 = scratch.v(sign * xTip * 0.955f * 0.79f, fy - 0.014f, fz + 0.026f)
        val fa1 = scratch.v(sign * xTip * 0.955f * 0.91f, fy + 0.008f, fz + 0.010f)
        val fa2 = scratch.v(sign * xTip * 0.955f * 0.985f, fy + 0.054f, fz + 0.002f)
        val fa3 = scratch.v(sign * xTip * 0.955f * 0.96f, fy + 0.138f, fz + 0.012f)

        flapEdgeStart[sIdx] = fNose
        flapCurve[sIdx][0] = fInM2; flapCurve[sIdx][1] = fInM1; flapCurve[sIdx][2] = fInR; flapCurve[sIdx][3] = fa0

        val dZ = -0.028f
        val dfInM2 = scratch.v(scratch.lx[fInM2], scratch.ly[fInM2], scratch.lz[fInM2] + dZ)
        val dfInM1 = scratch.v(scratch.lx[fInM1], scratch.ly[fInM1], scratch.lz[fInM1] + dZ)
        val dfInR = scratch.v(scratch.lx[fInR], scratch.ly[fInR], scratch.lz[fInR] + dZ)
        val dfa0 = scratch.v(scratch.lx[fa0], scratch.ly[fa0], scratch.lz[fa0] + dZ)
        val dfa1 = scratch.v(scratch.lx[fa1], scratch.ly[fa1], scratch.lz[fa1] + dZ)
        val dfa2 = scratch.v(scratch.lx[fa2], scratch.ly[fa2], scratch.lz[fa2] + dZ)

        // Guarantee outward +Z winding on every raised flap triangle so none get back-face culled
        fun addTopFlapTri(p0: Int, p1: Int, p2: Int) {
            val ax = scratch.lx[p1] - scratch.lx[p0]
            val ay = scratch.ly[p1] - scratch.ly[p0]
            val bx = scratch.lx[p2] - scratch.lx[p0]
            val by = scratch.ly[p2] - scratch.ly[p0]
            if (ax * by - ay * bx >= 0f) {
                scratch.tri(p0, p1, p2, MAT_WING_TOP, bias = 0.030f, cullBack = true)
            } else {
                scratch.tri(p0, p2, p1, MAT_WING_TOP, bias = 0.030f, cullBack = true)
            }
        }
        addTopFlapTri(fNose, fInM2, fInM1)
        addTopFlapTri(fNose, fInM1, fInR)
        addTopFlapTri(fNose, fInR, fa0)
        addTopFlapTri(fNose, fa0, fa1)
        addTopFlapTri(fNose, fa1, fa2)
        addTopFlapTri(fNose, fa2, fa3)

        if (sign < 0f) {
            // Soft stepped thickness lip along flap seam
            scratch.quad(fInM2, dfInM2, dfInM1, fInM1, MAT_FLAP_SHADOW, bias = 0.024f, cullBack = false)
            scratch.quad(fInM1, dfInM1, dfInR, fInR, MAT_FLAP_SHADOW, bias = 0.024f, cullBack = false)
            scratch.quad(fInR, dfInR, dfa0, fa0, MAT_EDGE, bias = 0.024f, cullBack = false)
            scratch.quad(fa0, dfa0, dfa1, fa1, MAT_EDGE, bias = 0.024f, cullBack = false)
            scratch.quad(fa1, dfa1, dfa2, fa2, MAT_EDGE, bias = 0.024f, cullBack = false)
        } else {
            scratch.quad(fInM1, dfInM1, dfInM2, fInM2, MAT_FLAP_SHADOW, bias = 0.024f, cullBack = false)
            scratch.quad(fInR, dfInR, dfInM1, fInM1, MAT_FLAP_SHADOW, bias = 0.024f, cullBack = false)
            scratch.quad(fa0, dfa0, dfInR, fInR, MAT_EDGE, bias = 0.024f, cullBack = false)
            scratch.quad(fa1, dfa1, dfa0, fa0, MAT_EDGE, bias = 0.024f, cullBack = false)
            scratch.quad(fa2, dfa2, dfa1, fa1, MAT_EDGE, bias = 0.024f, cullBack = false)
        }

        // Save glossy blue ridge piping endpoints (tucked cleanly inside the sharp nose tip)
        ridgeTipIdx[sIdx] = scratch.v(sign * 0.008f, noseY - 0.14f, 0.072f)
        ridgeRearIdx[sIdx] = scratch.v(sign * xRidge, tailY + 0.06f, 0.120f)
    }

    // 5. Rear M-shaped keel cross-section cap (true sculpted thickness!)
    scratch.quad(iLR, iKbl, iKbb, iLRb, MAT_EDGE, bias = 0.002f)
    scratch.quad(iKbr, iRR, iRRb, iKbb, MAT_EDGE, bias = 0.002f)
    scratch.tri(iKbl, iKbr, iKbb, MAT_BLUE_TRIM, bias = 0.005f)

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

    // Check whether the dorsal (top) face of the airplane faces the camera
    val d1x = rx[iRR] - rx[iLR]; val d1y = ry[iRR] - ry[iLR]; val d1z = rz[iRR] - rz[iLR]
    val d2x = rx[iNoseTop] - rx[iLR]; val d2y = ry[iNoseTop] - ry[iLR]; val d2z = rz[iNoseTop] - rz[iLR]
    val dorsalZ = d1x * d2y - d1y * d2x
    val isDorsalFacing = dorsalZ > -0.02f

    // --- Depth sort all faces back-to-front ---
    val fcCount = scratch.faceCount
    val fDepth = scratch.fDepth
    val fOrder = scratch.fOrder
    val fa = scratch.fa; val fb = scratch.fb; val fc = scratch.fc; val fd = scratch.fd
    val fBias = scratch.fBias

    for (i in 0 until fcCount) {
        fOrder[i] = i
        val dId = fd[i]
        val avgZ = if (dId >= 0) {
            (rz[fa[i]] + rz[fb[i]] + rz[fc[i]] + rz[dId]) * 0.25f
        } else {
            (rz[fa[i]] + rz[fb[i]] + rz[fc[i]]) / 3f
        }
        // Flip layer bias when viewing underside so upper flaps never pop through the belly!
        val signedBias = if (isDorsalFacing) fBias[i] else -fBias[i]
        fDepth[i] = avgZ + signedBias
    }

    // Insertion sort (small N, zero allocations, very fast at 120 FPS)
    for (i in 1 until fcCount) {
        val keyIdx = fOrder[i]
        val keyD = fDepth[keyIdx]
        var j = i - 1
        while (j >= 0 && fDepth[fOrder[j]] > keyD) {
            fOrder[j + 1] = fOrder[j]
            j--
        }
        fOrder[j + 1] = keyIdx
    }

    // Matte-ceramic palettes harmonized directly with the dark/light launcher icons
    val topShade = if (isDark) Color(0xFFD6E1F0) else Color(0xFFDCE5F2)
    val topLit = Color(0xFFFFFFFF)
    val deckShade = if (isDark) Color(0xFF7089B4) else Color(0xFF7E98C0)
    val deckLit = if (isDark) Color(0xFFC6D5EA) else Color(0xFFD0DFF2)
    val underShade = if (isDark) Color(0xFF4B638D) else Color(0xFF6681AA)
    val underLit = if (isDark) Color(0xFF9AB0D2) else Color(0xFFB2C8E4)
    val innerShade = if (isDark) Color(0xFF101E3D) else Color(0xFF1A3361)
    val innerLit = if (isDark) Color(0xFF2C4D8B) else Color(0xFF426AA8)
    val outerShade = if (isDark) Color(0xFF4B6490) else Color(0xFF6D88B3)
    val outerLit = if (isDark) Color(0xFFC2D3E8) else Color(0xFFD8E4F5)
    val edgeShade = if (isDark) Color(0xFF5E78A0) else Color(0xFF6C87B0)
    val edgeLit = if (isDark) Color(0xFFC8D7EC) else Color(0xFFDCE6F4)
    val flapShadowColor = if (isDark) Color(0xFF394F76) else Color(0xFF5B76A0)
    val blueShade = if (isDark) Color(0xFF1E58E2) else Color(0xFF1A49D2)
    val blueLit = if (isDark) Color(0xFF74C0FC) else Color(0xFF3B82F6)
    val hotGold = Color(0xFFFFD166)
    val hotCore = Color(0xFFFFF7DC)

    val seamStroke = Stroke(
        width = (radiusPx * 0.022f).coerceIn(0.45f, 1.0f),
        cap = StrokeCap.Round,
        join = StrokeJoin.Round
    )
    val path = scratch.path
    val fMat = scratch.fMat
    val fFlipZ = scratch.fFlipZ

    for (k in 0 until fcCount) {
        val i = fOrder[k]
        val ia = fa[i]; val ib = fb[i]; val ic = fc[i]; val id = fd[i]
        val mat = fMat[i]

        val e1x = rx[ib] - rx[ia]; val e1y = ry[ib] - ry[ia]; val e1z = rz[ib] - rz[ia]
        val e2x = rx[ic] - rx[ia]; val e2y = ry[ic] - ry[ia]; val e2z = rz[ic] - rz[ia]
        var nx = e1y * e2z - e1z * e2y
        var ny = e1z * e2x - e1x * e2z
        var nz = e1x * e2y - e1y * e2x
        val nLen = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        nx /= nLen; ny /= nLen; nz /= nLen

        // True back-face culling for closed top/bottom wing plates so layers never bleed through!
        if (fFlipZ[i] && nz < -0.04f) continue

        if (nz < 0f) {
            nx = -nx; ny = -ny; nz = -nz
        }

        val ndKey = max(0f, nx * KEY_LX + ny * KEY_LY + nz * KEY_LZ)
        val ndRim = max(0f, nx * RIM_LX + ny * RIM_LY + nz * RIM_LZ)
        val spec = max(0f, nx * KEY_HX + ny * KEY_HY + nz * KEY_HZ).pow(18f)

        var fillColor = when (mat) {
            MAT_WING_TOP -> {
                val c = lerp(topShade, topLit, (0.38f + ndKey * 0.62f + ndRim * 0.12f).coerceIn(0f, 1f))
                lerp(c, Color.White, (spec * 0.48f).coerceIn(0f, 0.56f))
            }
            MAT_DECK -> {
                val c = lerp(deckShade, deckLit, (0.18f + ndKey * 0.64f + ndRim * 0.22f).coerceIn(0f, 1f))
                lerp(c, Color.White, (spec * 0.22f).coerceIn(0f, 0.30f))
            }
            MAT_WING_UNDER -> {
                lerp(underShade, underLit, (0.20f + ndKey * 0.60f + ndRim * 0.24f).coerceIn(0f, 1f))
            }
            MAT_KEEL_INNER -> {
                lerp(innerShade, innerLit, (0.18f + ndKey * 0.56f + ndRim * 0.26f).coerceIn(0f, 1f))
            }
            MAT_KEEL_OUTER -> {
                val c = lerp(outerShade, outerLit, (0.24f + ndKey * 0.60f + ndRim * 0.22f).coerceIn(0f, 1f))
                lerp(c, Color.White, (spec * 0.24f).coerceIn(0f, 0.32f))
            }
            MAT_FLAP_SHADOW -> flapShadowColor
            MAT_BLUE_TRIM -> {
                val b = lerp(blueShade, blueLit, (0.28f + ndKey * 0.65f + ndRim * 0.25f).coerceIn(0f, 1f))
                val energized = lerp(b, hotGold, glow * 0.92f)
                lerp(energized, Color.White, (spec * 0.68f).coerceIn(0f, 0.78f))
            }
            else -> lerp(edgeShade, edgeLit, (0.24f + ndKey * 0.58f + ndRim * 0.22f).coerceIn(0f, 1f))
        }

        // Subtle warm ignition glow washing across ceramic facets during rocket charge
        if (glow > 0.02f && mat != MAT_BLUE_TRIM) {
            val wash = when (mat) {
                MAT_KEEL_INNER -> 0.34f
                MAT_DECK -> 0.16f
                else -> 0.10f
            }
            fillColor = lerp(fillColor, lerp(primary, hotGold, 0.85f), glow * wash)
        }

        path.reset()
        path.moveTo(sx[ia], sy[ia])
        path.lineTo(sx[ib], sy[ib])
        path.lineTo(sx[ic], sy[ic])
        if (id >= 0) {
            path.lineTo(sx[id], sy[id])
        }
        path.close()

        // Smooth molded gradient on main ceramic faces so facets blend effortlessly
        if (mat == MAT_WING_TOP || mat == MAT_DECK || mat == MAT_KEEL_OUTER || mat == MAT_WING_UNDER) {
            val tailX = (sx[ib] + sx[ic]) * 0.5f
            val tailY = (sy[ib] + sy[ic]) * 0.5f
            val brightEnd = lerp(fillColor, Color.White, if (mat == MAT_WING_TOP) 0.18f else 0.08f)
            val shadeEnd = lerp(
                fillColor,
                if (mat == MAT_WING_TOP) Color(0xFF9CB2D2) else if (isDark) Color(0xFF364E78) else Color(0xFF6A86AD),
                if (mat == MAT_WING_TOP) 0.10f else 0.20f
            )
            drawPath(
                path = path,
                brush = Brush.linearGradient(
                    colors = listOf(brightEnd.copy(alpha = alpha), shadeEnd.copy(alpha = alpha)),
                    start = Offset(sx[ia], sy[ia]),
                    end = Offset(tailX, tailY)
                )
            )
            // Hairline anti-seam fill to banish subpixel gaps between adjacent curved wing triangles
            drawPath(path = path, color = fillColor.copy(alpha = alpha), style = seamStroke)
        } else {
            drawPath(path = path, color = fillColor.copy(alpha = alpha))
            if (mat == MAT_KEEL_INNER || mat == MAT_EDGE) {
                drawPath(path = path, color = fillColor.copy(alpha = alpha * 0.88f), style = seamStroke)
            }
        }
    }

    // --- Crisp rounded 3D details on top when dorsal side faces viewer ---
    if (isDorsalFacing) {
        val pipeW = (radiusPx * 0.056f).coerceIn(1.1f, 2.5f)
        val specW = (pipeW * 0.36f).coerceIn(0.55f, 1.15f)
        val baseBlue = lerp(if (isDark) Color(0xFF2E74F0) else Color(0xFF1E56DC), hotGold, glow)
        val rimHighlight = lerp(if (isDark) Color(0xFFBAE6FD) else Color(0xFF93C5FD), hotCore, glow)
        val creasePath = scratch.creasePath
        val flapLineColor = (if (isDark) Color(0xFF324870) else Color(0xFF5D78A2)).copy(alpha = alpha * 0.56f)

        // Subtle curved overlap crease shadow line along the inner edge of BOTH matte-white flaps
        for (sIdx in 0..1) {
            val s = flapEdgeStart[sIdx]
            val cv = flapCurve[sIdx]
            creasePath.reset()
            creasePath.moveTo(sx[s], sy[s])
            creasePath.lineTo(sx[cv[0]], sy[cv[0]])
            creasePath.lineTo(sx[cv[1]], sy[cv[1]])
            creasePath.lineTo(sx[cv[2]], sy[cv[2]])
            creasePath.lineTo(sx[cv[3]], sy[cv[3]])
            drawPath(
                path = creasePath,
                color = flapLineColor,
                style = Stroke(
                    width = (radiusPx * 0.028f).coerceIn(0.65f, 1.4f),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // Glossy rounded azure-cobalt piping along BOTH V-trough spines!
            val pTip = Offset(sx[ridgeTipIdx[sIdx]], sy[ridgeTipIdx[sIdx]])
            val pRear = Offset(sx[ridgeRearIdx[sIdx]], sy[ridgeRearIdx[sIdx]])
            // Soft outer cobalt body
            drawLine(
                color = baseBlue.copy(alpha = alpha * 0.96f),
                start = pTip,
                end = pRear,
                strokeWidth = pipeW,
                cap = StrokeCap.Round
            )
            // Crisp glossy specular streak along the top of the blue piping
            drawLine(
                color = rimHighlight.copy(alpha = alpha * (0.72f + glow * 0.28f)),
                start = pTip,
                end = pRear,
                strokeWidth = specW,
                cap = StrokeCap.Round
            )

            // Crisp ceramic rim accent around the outer rounded wingtip corner (essential for Light Mode contrast!)
            if (!isDark) {
                creasePath.reset()
                creasePath.moveTo(sx[cornerRearTop[sIdx][0]], sy[cornerRearTop[sIdx][0]])
                creasePath.lineTo(sx[cornerRearTop[sIdx][1]], sy[cornerRearTop[sIdx][1]])
                creasePath.lineTo(sx[cornerRearTop[sIdx][2]], sy[cornerRearTop[sIdx][2]])
                creasePath.lineTo(sx[cornerRearTop[sIdx][3]], sy[cornerRearTop[sIdx][3]])
                drawPath(
                    path = creasePath,
                    color = lerp(Color(0xFF6B86AE), secondary, 0.2f).copy(alpha = alpha * 0.45f),
                    style = Stroke(
                        width = (radiusPx * 0.024f).coerceIn(0.6f, 1.2f),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
    } else {
        // When inverted/rolled upside down, softly accent the center keel spine so silhouette reads sharply
        val spineColor = lerp(if (isDark) Color(0xFF60A5FA) else Color(0xFF2563EB), hotGold, glow)
        drawLine(
            color = spineColor.copy(alpha = alpha * (0.65f + glow * 0.30f)),
            start = Offset(sx[iNoseBot], sy[iNoseBot]),
            end = Offset(sx[iKbb], sy[iKbb]),
            strokeWidth = (radiusPx * 0.044f).coerceIn(0.9f, 2.0f),
            cap = StrokeCap.Round
        )
    }
}
