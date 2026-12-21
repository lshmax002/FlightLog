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

// Normalized studio key light (upper-left-front) & cool sky rim bounce (lower-right-front)
private const val KEY_LX = -0.44f
private const val KEY_LY = 0.50f
private const val KEY_LZ = 0.75f

private const val RIM_LX = 0.68f
private const val RIM_LY = -0.34f
private const val RIM_LZ = 0.65f

private val KEY_H_LEN = sqrt(KEY_LX * KEY_LX + KEY_LY * KEY_LY + (KEY_LZ + 1f) * (KEY_LZ + 1f))
private val KEY_HX = KEY_LX / KEY_H_LEN
private val KEY_HY = KEY_LY / KEY_H_LEN
private val KEY_HZ = (KEY_LZ + 1f) / KEY_H_LEN

/**
 * Renders a sculpted, thick, beveled 3D matte-ceramic paper airplane closely faithful to
 * `img_launcher_male_dark.png` & `img_launcher_male_light.png`:
 *  - Open deep navy V-trough central keel with M-shaped solid rear thickness
 *  - Twin glossy cobalt-sky rounded ridge spines & specular white rim highlights
 *  - Smooth steel-blue inner wing decks
 *  - Raised matte-white folded upper flaps with softly rounded outer trailing corners
 *  - Real 3D rotation, back-face culling, painter depth sorting, and wing-folding rocket morph
 *
 * @param headingDeg Clockwise rotation in screen plane from straight UP (0° = UP, +48° = upper-right).
 * @param bankDeg Axial roll around the nose-to-tail axis (rotates keel & wings in true 3D).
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

    // Key sculptural dimensions tuned for a slimmer, sleeker paper airplane silhouette
    val sTip = 1f + (0.22f - 1f) * f
    val sRidge = 1f + (0.50f - 1f) * f
    val keelZ = -0.50f + (-0.30f - (-0.50f)) * f
    val noseY = 1.42f + (1.48f - 1.42f) * f
    val tailY = -0.76f + (-0.74f - (-0.76f)) * f
    val thick = 0.046f

    val xTip = 0.78f * sTip
    val xRidge = 0.12f * sRidge
    val xKeelHalf = 0.024f * sRidge
    val keelRearY = tailY + (0.14f + (0.04f - 0.14f) * f) // Slightly tucked forward like real folded paper

    scratch.reset()

    // Core spine vertices
    val iNoseTop = scratch.v(0f, noseY, 0.060f)
    val iNoseBot = scratch.v(0f, noseY - 0.03f, 0.015f)
    val iNoseKeel = scratch.v(0f, noseY - 0.18f, -0.005f)
    val iNoseKeelDeep = scratch.v(0f, noseY - 0.18f, -0.014f)

    val iLR = scratch.v(-xRidge, tailY + 0.06f, 0.095f)
    val iRR = scratch.v(xRidge, tailY + 0.06f, 0.095f)
    val iKbl = scratch.v(-xKeelHalf, keelRearY, keelZ)
    val iKbr = scratch.v(xKeelHalf, keelRearY, keelZ)
    val iKbb = scratch.v(0f, keelRearY - 0.012f, keelZ - thick * 0.85f)
    val iLRb = scratch.v(-xRidge - 0.024f, tailY + 0.055f, 0.095f - thick)
    val iRRb = scratch.v(xRidge + 0.024f, tailY + 0.055f, 0.095f - thick)

    // 1. Deep shadowed V-trough INNER walls (consistent inward normals)
    scratch.tri(iNoseTop, iLR, iKbl, MAT_KEEL_INNER, bias = -0.002f, cullBack = false)
    scratch.tri(iNoseTop, iKbl, iNoseKeel, MAT_KEEL_INNER, bias = -0.002f, cullBack = false)
    scratch.tri(iNoseTop, iKbr, iRR, MAT_KEEL_INNER, bias = -0.002f, cullBack = false)
    scratch.tri(iNoseTop, iNoseKeel, iKbr, MAT_KEEL_INNER, bias = -0.002f, cullBack = false)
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

        val tz = -0.015f
        val a0 = scratch.v(sign * xTip * 0.84f, tailY - 0.018f, tz + 0.012f)
        val a1 = scratch.v(sign * xTip * 0.94f, tailY + 0.006f, tz + 0.004f)
        val a2 = scratch.v(sign * xTip * 0.99f, tailY + 0.055f, tz + 0.002f)
        val a3 = scratch.v(sign * xTip * 0.96f, tailY + 0.135f, tz + 0.010f)
        cornerRearTop[sIdx][0] = a0; cornerRearTop[sIdx][1] = a1; cornerRearTop[sIdx][2] = a2; cornerRearTop[sIdx][3] = a3

        val b0 = scratch.v(sign * xTip * 0.985f * 0.84f, tailY - 0.006f, tz - thick + 0.012f)
        val b1 = scratch.v(sign * xTip * 0.985f * 0.94f, tailY + 0.018f, tz - thick + 0.004f)
        val b2 = scratch.v(sign * xTip * 0.985f * 0.99f, tailY + 0.067f, tz - thick + 0.002f)
        val b3 = scratch.v(sign * xTip * 0.985f * 0.96f, tailY + 0.147f, tz - thick + 0.010f)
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

        // 4. Layered matte-white upper folded wing flap (inset slightly so outer beveled rim peeks out!)
        val zLift = 0.026f
        val fNose = scratch.v(sign * (0.042f + (0.020f - 0.042f) * f), noseY - 0.16f, 0.068f + zLift)
        val fInM2 = scratch.v(sign * (0.22f * sTip), tailY + (noseY - tailY) * 0.50f, 0.058f + zLift)
        val fInM1 = scratch.v(sign * (0.32f * sTip), tailY + (noseY - tailY) * 0.24f, 0.048f + zLift)
        val fInR = scratch.v(sign * (0.40f * sTip), tailY + 0.065f, 0.036f + zLift)
        val fy = tailY + 0.022f
        val fz = tz + zLift + 0.004f
        val fa0 = scratch.v(sign * xTip * 0.955f * 0.84f, fy - 0.018f, fz + 0.012f)
        val fa1 = scratch.v(sign * xTip * 0.955f * 0.94f, fy + 0.006f, fz + 0.004f)
        val fa2 = scratch.v(sign * xTip * 0.955f * 0.99f, fy + 0.055f, fz + 0.002f)
        val fa3 = scratch.v(sign * xTip * 0.955f * 0.96f, fy + 0.135f, fz + 0.010f)

        flapEdgeStart[sIdx] = fNose
        flapCurve[sIdx][0] = fInM2; flapCurve[sIdx][1] = fInM1; flapCurve[sIdx][2] = fInR; flapCurve[sIdx][3] = fa0

        val dZ = -0.022f
        val dfInM2 = scratch.v(scratch.lx[fInM2], scratch.ly[fInM2], scratch.lz[fInM2] + dZ)
        val dfInM1 = scratch.v(scratch.lx[fInM1], scratch.ly[fInM1], scratch.lz[fInM1] + dZ)
        val dfInR = scratch.v(scratch.lx[fInR], scratch.ly[fInR], scratch.lz[fInR] + dZ)
        val dfa0 = scratch.v(scratch.lx[fa0], scratch.ly[fa0], scratch.lz[fa0] + dZ)
        val dfa1 = scratch.v(scratch.lx[fa1], scratch.ly[fa1], scratch.lz[fa1] + dZ)
        val dfa2 = scratch.v(scratch.lx[fa2], scratch.ly[fa2], scratch.lz[fa2] + dZ)

        if (sign < 0f) {
            // Consistent outward +Z winding for left wing flap
            scratch.tri(fNose, fInM2, fInM1, MAT_WING_TOP, bias = 0.026f, cullBack = true)
            scratch.tri(fNose, fInM1, fInR, MAT_WING_TOP, bias = 0.026f, cullBack = true)
            scratch.tri(fNose, fInR, fa0, MAT_WING_TOP, bias = 0.026f, cullBack = true)
            scratch.tri(fNose, fa0, fa1, MAT_WING_TOP, bias = 0.026f, cullBack = true)
            scratch.tri(fNose, fa1, fa2, MAT_WING_TOP, bias = 0.026f, cullBack = true)
            scratch.tri(fNose, fa2, fa3, MAT_WING_TOP, bias = 0.026f, cullBack = true)
            // Soft stepped thickness lip along flap seam
            scratch.quad(fInM2, dfInM2, dfInM1, fInM1, MAT_FLAP_SHADOW, bias = 0.022f, cullBack = true)
            scratch.quad(fInM1, dfInM1, dfInR, fInR, MAT_FLAP_SHADOW, bias = 0.022f, cullBack = true)
            scratch.quad(fInR, dfInR, dfa0, fa0, MAT_EDGE, bias = 0.022f, cullBack = true)
            scratch.quad(fa0, dfa0, dfa1, fa1, MAT_EDGE, bias = 0.022f, cullBack = true)
            scratch.quad(fa1, dfa1, dfa2, fa2, MAT_EDGE, bias = 0.022f, cullBack = true)
        } else {
            // Consistent outward +Z winding for right wing flap
            scratch.tri(fNose, fInM1, fInM2, MAT_WING_TOP, bias = 0.026f, cullBack = true)
            scratch.tri(fNose, fInR, fInM1, MAT_WING_TOP, bias = 0.026f, cullBack = true)
            scratch.tri(fNose, fa0, fInR, MAT_WING_TOP, bias = 0.026f, cullBack = true)
            scratch.tri(fNose, fa1, fa0, MAT_WING_TOP, bias = 0.026f, cullBack = true)
            scratch.tri(fNose, fa2, fa1, MAT_WING_TOP, bias = 0.026f, cullBack = true)
            scratch.tri(fNose, fa3, fa2, MAT_WING_TOP, bias = 0.026f, cullBack = true)
            scratch.quad(fInM1, dfInM1, dfInM2, fInM2, MAT_FLAP_SHADOW, bias = 0.022f, cullBack = true)
            scratch.quad(fInR, dfInR, dfInM1, fInM1, MAT_FLAP_SHADOW, bias = 0.022f, cullBack = true)
            scratch.quad(fa0, dfa0, dfInR, fInR, MAT_EDGE, bias = 0.022f, cullBack = true)
            scratch.quad(fa1, dfa1, dfa0, fa0, MAT_EDGE, bias = 0.022f, cullBack = true)
            scratch.quad(fa2, dfa2, dfa1, fa1, MAT_EDGE, bias = 0.022f, cullBack = true)
        }

        // Save glossy blue ridge piping endpoints (drawn as crisp rounded 3D tubes!)
        ridgeTipIdx[sIdx] = scratch.v(sign * 0.012f, noseY - 0.02f, 0.068f)
        ridgeRearIdx[sIdx] = scratch.v(sign * xRidge, tailY + 0.06f, 0.112f)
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
    val camDist = 3.65f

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
    val topShade = if (isDark) Color(0xFFB5C7E0) else Color(0xFFC8D7EB)
    val topLit = if (isDark) Color(0xFFFAFCFF) else Color(0xFFFFFFFF)
    val deckShade = if (isDark) Color(0xFF7289B2) else Color(0xFF8CA5C9)
    val deckLit = if (isDark) Color(0xFFD4E1F2) else Color(0xFFE0EBF9)
    val underShade = if (isDark) Color(0xFF516991) else Color(0xFF708AB2)
    val underLit = if (isDark) Color(0xFFA2B8D8) else Color(0xFFBBD0E9)
    val innerShade = if (isDark) Color(0xFF1A2B4C) else Color(0xFF284675)
    val innerLit = if (isDark) Color(0xFF365792) else Color(0xFF4F74AE)
    val outerShade = if (isDark) Color(0xFF4F6892) else Color(0xFF728CB6)
    val outerLit = if (isDark) Color(0xFFC3D3E8) else Color(0xFFD8E4F5)
    val edgeShade = if (isDark) Color(0xFF6780A6) else Color(0xFF7690B5)
    val edgeLit = if (isDark) Color(0xFFD2E0F2) else Color(0xFFE4ECF8)
    val flapShadowColor = if (isDark) Color(0xFF445B80) else Color(0xFF718BB0)
    val blueShade = if (isDark) Color(0xFF2563EB) else Color(0xFF1D4ED8)
    val blueLit = if (isDark) Color(0xFF7CC4FA) else Color(0xFF3B82F6)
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
                val c = lerp(topShade, topLit, (0.32f + ndKey * 0.64f + ndRim * 0.14f).coerceIn(0f, 1f))
                lerp(c, Color.White, (spec * 0.44f).coerceIn(0f, 0.52f))
            }
            MAT_DECK -> {
                val c = lerp(deckShade, deckLit, (0.24f + ndKey * 0.62f + ndRim * 0.22f).coerceIn(0f, 1f))
                lerp(c, Color.White, (spec * 0.28f).coerceIn(0f, 0.35f))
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
            val brightEnd = lerp(fillColor, Color.White, if (mat == MAT_WING_TOP) 0.14f else 0.08f)
            val shadeEnd = lerp(fillColor, if (isDark) Color(0xFF334A70) else Color(0xFF6A86AD), 0.14f)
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
        val pipeW = (radiusPx * 0.068f).coerceIn(1.3f, 3.0f)
        val specW = (pipeW * 0.36f).coerceIn(0.6f, 1.3f)
        val baseBlue = lerp(if (isDark) Color(0xFF3B82F6) else Color(0xFF2563EB), hotGold, glow)
        val rimHighlight = lerp(if (isDark) Color(0xFFBAE6FD) else Color(0xFF93C5FD), hotCore, glow)
        val creasePath = scratch.creasePath
        val flapLineColor = (if (isDark) Color(0xFF3D547A) else Color(0xFF6F89AE)).copy(alpha = alpha * 0.56f)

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
