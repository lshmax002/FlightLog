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
 * Material classes for the purely procedural matte-ceramic 3D paper airplane model.
 */
private const val MAT_WING_TOP = 0      // Raised matte-white folded upper wing flap
private const val MAT_DECK = 1          // Smooth satin steel-blue inner wing deck beneath the flap
private const val MAT_WING_UNDER = 2    // Underside ceramic plate (visible when rolled/inverted)
private const val MAT_KEEL_INNER = 3    // Deep velvety-navy inner V-trough wall
private const val MAT_KEEL_OUTER = 4    // Sculpted metallic silver-blue outer underside of the V-keel
private const val MAT_EDGE = 5          // Thick beveled ceramic paper edge & rear M-cap
private const val MAT_BLUE_TRIM = 6     // Deep sapphire rear keel bevel accent
private const val MAT_FLAP_SHADOW = 7   // Soft stepped shadow lip beneath the curved folded flap

private const val MAX_VERTS = 96
private const val MAX_FACES = 112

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
private const val KEY_LX = -0.54f
private const val KEY_LY = 0.56f
private const val KEY_LZ = 0.63f

private const val RIM_LX = 0.72f
private const val RIM_LY = -0.20f
private const val RIM_LZ = 0.66f

private val KEY_H_LEN = sqrt(KEY_LX * KEY_LX + KEY_LY * KEY_LY + (KEY_LZ + 1f) * (KEY_LZ + 1f))
private val KEY_HX = KEY_LX / KEY_H_LEN
private val KEY_HY = KEY_LY / KEY_H_LEN
private val KEY_HZ = (KEY_LZ + 1f) / KEY_H_LEN

/**
 * Returns a [Brush.linearGradient] only when [start] and [end] are separated by at least
 * ~0.8 px so Skia/HWUI never receives a degenerate zero-length gradient during steep 3D spins.
 */
private fun safeLinearGradient(
    start: Offset,
    end: Offset,
    colors: List<Color>
): Brush? {
    val dx = end.x - start.x
    val dy = end.y - start.y
    return if (dx * dx + dy * dy >= 0.64f) {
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
    return if (dx * dx + dy * dy >= 0.64f) {
        Brush.linearGradient(colorStops = colorStops, start = start, end = end)
    } else {
        null
    }
}

/**
 * Purely procedural sculpted 3D matte-ceramic paper airplane rendered directly on Compose Canvas:
 *  - Generously flared dart proportions with thick beveled ceramic edges & pillowy rounded wingtips
 *  - Deep velvety-navy central V-trough with solid M-shaped rear keel cross-section
 *  - Twin parallel bright-blue anodized brushed metallic ridge folds flanking the trough
 *  - Exposed smooth cool steel-blue inner wing decks
 *  - Raised matte-white folded upper wing flaps whose inner crease curves gracefully to converge
 *    around the upper-middle body (not all radiating from the nose tip)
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

    // Wide, sculpted ceramic dart silhouette with unmistakable twin center fold ridges
    val sTip = 1f + (0.22f - 1f) * f
    val sRidge = 1f + (0.46f - 1f) * f
    val keelZ = -0.49f + (-0.28f - (-0.49f)) * f
    val noseY = 1.42f + (1.55f - 1.42f) * f
    val tailY = -0.78f + (-0.74f - (-0.78f)) * f
    val thick = 0.060f

    val xTip = 0.87f * sTip
    val xRidge = 0.168f * sRidge
    val xKeelHalf = 0.028f * sRidge
    val keelRearY = tailY + (0.11f + (0.04f - 0.11f) * f)

    scratch.reset()

    // Core spine vertices
    val iNoseTop = scratch.v(0f, noseY, 0.070f)
    val iNoseBot = scratch.v(0f, noseY - 0.04f, 0.018f)
    val iNoseKeel = scratch.v(0f, noseY - 0.18f, -0.010f)
    val iNoseKeelDeep = scratch.v(0f, noseY - 0.18f, -0.026f)

    val iLR = scratch.v(-xRidge, tailY + 0.06f, 0.116f)
    val iRR = scratch.v(xRidge, tailY + 0.06f, 0.116f)
    val iKbl = scratch.v(-xKeelHalf, keelRearY, keelZ)
    val iKbr = scratch.v(xKeelHalf, keelRearY, keelZ)
    val iKbb = scratch.v(0f, keelRearY - 0.015f, keelZ - thick * 0.86f)
    val iLRb = scratch.v(-xRidge - 0.024f, tailY + 0.052f, 0.116f - thick)
    val iRRb = scratch.v(xRidge + 0.024f, tailY + 0.052f, 0.116f - thick)

    // 1. Deep shadowed velvety-navy V-trough INNER walls
    scratch.tri(iNoseTop, iLR, iKbl, MAT_KEEL_INNER, bias = -0.003f, cullBack = false)
    scratch.tri(iNoseTop, iKbl, iNoseKeel, MAT_KEEL_INNER, bias = -0.003f, cullBack = false)
    scratch.tri(iNoseTop, iKbr, iRR, MAT_KEEL_INNER, bias = -0.003f, cullBack = false)
    scratch.tri(iNoseTop, iNoseKeel, iKbr, MAT_KEEL_INNER, bias = -0.003f, cullBack = false)
    scratch.quad(iNoseKeel, iKbl, iKbr, iNoseKeelDeep, MAT_KEEL_INNER, bias = -0.001f, cullBack = false)

    // 2. Sculpted outer underside of the V-keel (satin silver-blue ceramic)
    scratch.tri(iNoseBot, iKbb, iLRb, MAT_KEEL_OUTER, bias = -0.001f, cullBack = false)
    scratch.tri(iNoseBot, iRRb, iKbb, MAT_KEEL_OUTER, bias = -0.001f, cullBack = false)
    scratch.quad(iNoseKeel, iNoseBot, iKbb, iKbl, MAT_KEEL_OUTER, bias = -0.001f, cullBack = false)
    scratch.quad(iNoseKeel, iKbr, iKbb, iNoseBot, MAT_KEEL_OUTER, bias = -0.001f, cullBack = false)

    val flapInnerVerts = Array(2) { IntArray(5) } // Rear-deck fold -> mid-body elbow -> upper shoulder
    val ridgeTipIdx = IntArray(2)
    val ridgeRearIdx = IntArray(2)
    val cornerRearTop = Array(2) { IntArray(4) }
    val flapOuterTipIdx = IntArray(2)

    // Helper ensuring +Z outward winding for dorsal triangles so none get accidentally culled
    fun addDorsalTri(p0: Int, p1: Int, p2: Int, mat: Int, bias: Float) {
        val ax = scratch.lx[p1] - scratch.lx[p0]
        val ay = scratch.ly[p1] - scratch.ly[p0]
        val bx = scratch.lx[p2] - scratch.lx[p0]
        val by = scratch.ly[p2] - scratch.ly[p0]
        if (ax * by - ay * bx >= 0f) {
            scratch.tri(p0, p1, p2, mat, bias = bias, cullBack = true)
        } else {
            scratch.tri(p0, p2, p1, mat, bias = bias, cullBack = true)
        }
    }

    // 3. Base steel-blue inner wing decks, underside plates, rounded wingtips & thick ceramic edges
    for (sIdx in 0..1) {
        val sign = if (sIdx == 0) -1f else 1f
        val rTop = if (sign < 0f) iLR else iRR
        val rBot = if (sign < 0f) iLRb else iRRb

        val tz = -0.026f
        // Generously rounded pillowy rear wingtip arc
        val a0 = scratch.v(sign * xTip * 0.72f, tailY - 0.010f, tz + 0.022f)
        val a1 = scratch.v(sign * xTip * 0.88f, tailY + 0.010f, tz + 0.008f)
        val a2 = scratch.v(sign * xTip * 0.985f, tailY + 0.068f, tz + 0.002f)
        val a3 = scratch.v(sign * xTip * 0.965f, tailY + 0.168f, tz + 0.014f)
        cornerRearTop[sIdx][0] = a0; cornerRearTop[sIdx][1] = a1
        cornerRearTop[sIdx][2] = a2; cornerRearTop[sIdx][3] = a3

        val b0 = scratch.v(sign * xTip * 0.982f * 0.72f, tailY + 0.001f, tz - thick + 0.022f)
        val b1 = scratch.v(sign * xTip * 0.982f * 0.88f, tailY + 0.021f, tz - thick + 0.008f)
        val b2 = scratch.v(sign * xTip * 0.982f * 0.985f, tailY + 0.079f, tz - thick + 0.002f)
        val b3 = scratch.v(sign * xTip * 0.982f * 0.965f, tailY + 0.179f, tz - thick + 0.014f)

        // Smooth inner deck (exposed steel-blue ceramic valley between ridge & outer flap)
        addDorsalTri(iNoseTop, rTop, a0, MAT_DECK, 0f)
        addDorsalTri(iNoseTop, a0, a1, MAT_DECK, 0f)
        addDorsalTri(iNoseTop, a1, a2, MAT_DECK, 0f)
        addDorsalTri(iNoseTop, a2, a3, MAT_DECK, 0f)

        if (sign < 0f) {
            // Underside plate (outward normal -Z)
            scratch.tri(iNoseBot, rBot, b0, MAT_WING_UNDER, bias = 0f, cullBack = true)
            scratch.tri(iNoseBot, b0, b1, MAT_WING_UNDER, bias = 0f, cullBack = true)
            scratch.tri(iNoseBot, b1, b2, MAT_WING_UNDER, bias = 0f, cullBack = true)
            scratch.tri(iNoseBot, b2, b3, MAT_WING_UNDER, bias = 0f, cullBack = true)
            // Thick ceramic trailing & leading edges
            scratch.quad(a0, rTop, rBot, b0, MAT_EDGE, bias = 0.001f)
            scratch.quad(a1, a0, b0, b1, MAT_EDGE, bias = 0.001f)
            scratch.quad(a2, a1, b1, b2, MAT_EDGE, bias = 0.001f)
            scratch.quad(a3, a2, b2, b3, MAT_EDGE, bias = 0.001f)
            scratch.quad(iNoseTop, iNoseBot, b3, a3, MAT_EDGE, bias = 0.001f)
        } else {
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

        // 4. Sculpted matte-white upper folded wing flap!
        //    Unlike a naive fan converging to the nose tip, the inner folded edge starts out on the
        //    rear wing deck (exposing a wide steel-blue valley), sweeps diagonally inward to a soft
        //    rounded mid-body elbow (~y = 0.16), and converges cleanly into the upper-mid spine
        //    alongside the bright-blue ridge.
        val zLift = 0.036f
        // Leading-edge anchor points hugging the outer wing sweep
        val fRearOut = scratch.v(sign * (xTip * 0.72f), tailY + 0.010f, tz + zLift + 0.024f)
        val fTip1 = scratch.v(sign * (xTip * 0.88f), tailY + 0.028f, tz + zLift + 0.012f)
        val fTip2 = scratch.v(sign * (xTip * 0.98f), tailY + 0.084f, tz + zLift + 0.006f)
        val fTip3 = scratch.v(sign * (xTip * 0.96f), tailY + 0.180f, tz + zLift + 0.016f)
        val fLeadMid = scratch.v(sign * (xTip * 0.50f), 0.24f, 0.044f + zLift)
        val fLeadUp = scratch.v(sign * (xTip * 0.24f), 0.86f, 0.062f + zLift)
        val fTop = scratch.v(sign * (0.042f + (0.016f - 0.042f) * f), noseY - 0.15f, 0.070f + zLift)
        flapOuterTipIdx[sIdx] = fTip2

        // Inner curved fold edge: starts wide on rear deck -> converges to mid-body elbow -> hugs upper ridge
        val iRearIn = scratch.v(sign * (xTip * 0.56f), tailY + 0.036f, tz + zLift + 0.022f)
        val iDiagMid = scratch.v(sign * (xTip * 0.38f), -0.32f, 0.028f + zLift)
        val iElbow = scratch.v(sign * (xRidge + 0.105f * sTip), 0.14f, 0.046f + zLift)
        val iUpperMid = scratch.v(sign * (xRidge * 0.90f + 0.020f * sTip), 0.62f, 0.064f + zLift)
        val iUpperEnd = scratch.v(sign * (0.046f + (0.018f - 0.046f) * f), 1.18f, 0.070f + zLift)

        flapInnerVerts[sIdx][0] = iRearIn
        flapInnerVerts[sIdx][1] = iDiagMid
        flapInnerVerts[sIdx][2] = iElbow
        flapInnerVerts[sIdx][3] = iUpperMid
        flapInnerVerts[sIdx][4] = iUpperEnd

        // Stepped shadow bevel directly underneath the curved inner fold edge
        val dZ = -0.028f
        val dRearIn = scratch.v(scratch.lx[iRearIn], scratch.ly[iRearIn], scratch.lz[iRearIn] + dZ)
        val dDiagMid = scratch.v(scratch.lx[iDiagMid], scratch.ly[iDiagMid], scratch.lz[iDiagMid] + dZ)
        val dElbow = scratch.v(scratch.lx[iElbow], scratch.ly[iElbow], scratch.lz[iElbow] + dZ)
        val dUpperMid = scratch.v(scratch.lx[iUpperMid], scratch.ly[iUpperMid], scratch.lz[iUpperMid] + dZ)
        val dUpperEnd = scratch.v(scratch.lx[iUpperEnd], scratch.ly[iUpperEnd], scratch.lz[iUpperEnd] + dZ)

        // Build clean quad/tri mesh strip spanning between inner fold curve & outer leading edge
        // (zero starburst fan seams converging on the nose apex!)
        addDorsalTri(iRearIn, fRearOut, fTip1, MAT_WING_TOP, 0.030f)
        addDorsalTri(iRearIn, fTip1, fTip2, MAT_WING_TOP, 0.030f)
        addDorsalTri(iRearIn, fTip2, fTip3, MAT_WING_TOP, 0.030f)
        addDorsalTri(iRearIn, fTip3, iDiagMid, MAT_WING_TOP, 0.030f)
        addDorsalTri(iDiagMid, fTip3, fLeadMid, MAT_WING_TOP, 0.030f)
        addDorsalTri(iDiagMid, fLeadMid, iElbow, MAT_WING_TOP, 0.030f)
        addDorsalTri(iElbow, fLeadMid, fLeadUp, MAT_WING_TOP, 0.030f)
        addDorsalTri(iElbow, fLeadUp, iUpperMid, MAT_WING_TOP, 0.030f)
        addDorsalTri(iUpperMid, fLeadUp, iUpperEnd, MAT_WING_TOP, 0.030f)
        addDorsalTri(iUpperEnd, fLeadUp, fTop, MAT_WING_TOP, 0.030f)

        // Soft stepped thickness lip along the mid-converging curved flap boundary
        if (sign < 0f) {
            scratch.quad(iRearIn, dRearIn, dDiagMid, iDiagMid, MAT_FLAP_SHADOW, bias = 0.024f)
            scratch.quad(iDiagMid, dDiagMid, dElbow, iElbow, MAT_FLAP_SHADOW, bias = 0.024f)
            scratch.quad(iElbow, dElbow, dUpperMid, iUpperMid, MAT_FLAP_SHADOW, bias = 0.024f)
            scratch.quad(iUpperMid, dUpperMid, dUpperEnd, iUpperEnd, MAT_FLAP_SHADOW, bias = 0.024f)
        } else {
            scratch.quad(iDiagMid, dDiagMid, dRearIn, iRearIn, MAT_FLAP_SHADOW, bias = 0.024f)
            scratch.quad(iElbow, dElbow, dDiagMid, iDiagMid, MAT_FLAP_SHADOW, bias = 0.024f)
            scratch.quad(iUpperMid, dUpperMid, dElbow, iElbow, MAT_FLAP_SHADOW, bias = 0.024f)
            scratch.quad(iUpperEnd, dUpperEnd, dUpperMid, iUpperMid, MAT_FLAP_SHADOW, bias = 0.024f)
        }

        // Save twin bright-blue brushed metallic ridge endpoints flanking the deep navy V-trough
        ridgeTipIdx[sIdx] = scratch.v(sign * (0.032f * sRidge), noseY - 0.16f, 0.074f)
        ridgeRearIdx[sIdx] = scratch.v(sign * xRidge, tailY + 0.06f, 0.120f)
    }

    // 5. Rear M-shaped keel cross-section cap (true sculpted ceramic thickness)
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
    val d1x = rx[iRR] - rx[iLR]; val d1y = ry[iRR] - ry[iLR]
    val d2x = rx[iNoseTop] - rx[iLR]; val d2y = ry[iNoseTop] - ry[iLR]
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
        val signedBias = if (isDorsalFacing) fBias[i] else -fBias[i]
        fDepth[i] = avgZ + signedBias
    }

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

    // Matte-ceramic & bright-blue brushed anodized palettes
    val topShade = if (isDark) Color(0xFFD5E0EF) else Color(0xFFDCE5F2)
    val topLit = Color(0xFFFFFFFF)
    val deckShade = if (isDark) Color(0xFF708CB8) else Color(0xFF819CC4)
    val deckLit = if (isDark) Color(0xFFCFDCEF) else Color(0xFFD9E5F5)
    val underShade = if (isDark) Color(0xFF4D6691) else Color(0xFF6985AE)
    val underLit = if (isDark) Color(0xFF9EB4D5) else Color(0xFFB5CAE5)
    val innerShade = if (isDark) Color(0xFF0A1630) else Color(0xFF13274F)
    val innerLit = if (isDark) Color(0xFF233F75) else Color(0xFF335793)
    val outerShade = if (isDark) Color(0xFF4E6894) else Color(0xFF708BB5)
    val outerLit = if (isDark) Color(0xFFC5D5EA) else Color(0xFFDCE7F7)
    val edgeShade = if (isDark) Color(0xFF5D78A3) else Color(0xFF708BB5)
    val edgeLit = if (isDark) Color(0xFFD2DFEF) else Color(0xFFE3ECF8)
    val flapShadowColor = if (isDark) Color(0xFF324870) else Color(0xFF55719C)
    val blueShade = if (isDark) Color(0xFF1755DF) else Color(0xFF1549CC)
    val blueLit = if (isDark) Color(0xFF64C8FF) else Color(0xFF3B82F6)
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

    // Hoist shared fuselage nose-to-tail shading gradients (safe against zero-length projection)
    val nosePt = Offset(sx[iNoseTop], sy[iNoseTop])
    val tailMidPt = Offset((sx[iLR] + sx[iRR]) * 0.5f, (sy[iLR] + sy[iRR]) * 0.5f)
    val topSheetBrush = safeLinearGradient(
        start = nosePt,
        end = tailMidPt,
        colors = listOf(
            lerp(topLit, hotCore, glow * 0.14f).copy(alpha = alpha),
            lerp(topShade, hotGold, glow * 0.08f).copy(alpha = alpha)
        )
    )
    val deckSheetBrush = safeLinearGradient(
        start = nosePt,
        end = tailMidPt,
        colors = listOf(
            lerp(deckLit, hotGold, glow * 0.18f).copy(alpha = alpha),
            lerp(deckShade, Color(0xFF6B86B2), 0.12f).copy(alpha = alpha)
        )
    )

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

        if (fFlipZ[i] && nz < -0.04f) continue
        if (nz < 0f) {
            nx = -nx; ny = -ny; nz = -nz
        }

        val ndKey = max(0f, nx * KEY_LX + ny * KEY_LY + nz * KEY_LZ)
        val ndRim = max(0f, nx * RIM_LX + ny * RIM_LY + nz * RIM_LZ)
        val spec = max(0f, nx * KEY_HX + ny * KEY_HY + nz * KEY_HZ).pow(18f)

        var fillColor = when (mat) {
            MAT_WING_TOP -> {
                val c = lerp(topShade, topLit, (0.42f + ndKey * 0.58f + ndRim * 0.10f).coerceIn(0f, 1f))
                lerp(c, Color.White, (spec * 0.44f).coerceIn(0f, 0.52f))
            }
            MAT_DECK -> {
                val c = lerp(deckShade, deckLit, (0.20f + ndKey * 0.62f + ndRim * 0.22f).coerceIn(0f, 1f))
                lerp(c, Color.White, (spec * 0.22f).coerceIn(0f, 0.30f))
            }
            MAT_WING_UNDER -> lerp(underShade, underLit, (0.20f + ndKey * 0.60f + ndRim * 0.24f).coerceIn(0f, 1f))
            MAT_KEEL_INNER -> lerp(innerShade, innerLit, (0.18f + ndKey * 0.56f + ndRim * 0.26f).coerceIn(0f, 1f))
            MAT_KEEL_OUTER -> {
                val c = lerp(outerShade, outerLit, (0.26f + ndKey * 0.58f + ndRim * 0.22f).coerceIn(0f, 1f))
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

        when (mat) {
            MAT_WING_TOP -> {
                // Blend adjacent triangles smoothly as ONE unified ceramic flap sheet
                if (topSheetBrush != null) {
                    drawPath(path = path, brush = topSheetBrush)
                } else {
                    drawPath(path = path, color = fillColor.copy(alpha = alpha))
                }
                // Light per-facet directional tint to preserve gentle 3D camber while hiding internal edges
                drawPath(path = path, color = fillColor.copy(alpha = alpha * 0.24f))
                drawPath(path = path, color = fillColor.copy(alpha = alpha * 0.42f), style = seamStroke)
            }
            MAT_DECK -> {
                if (deckSheetBrush != null) {
                    drawPath(path = path, brush = deckSheetBrush)
                } else {
                    drawPath(path = path, color = fillColor.copy(alpha = alpha))
                }
                drawPath(path = path, color = fillColor.copy(alpha = alpha * 0.34f))
                drawPath(path = path, color = fillColor.copy(alpha = alpha * 0.50f), style = seamStroke)
            }
            else -> {
                drawPath(path = path, color = fillColor.copy(alpha = alpha))
                if (mat == MAT_KEEL_INNER || mat == MAT_EDGE || mat == MAT_KEEL_OUTER || mat == MAT_WING_UNDER) {
                    drawPath(path = path, color = fillColor.copy(alpha = alpha * 0.85f), style = seamStroke)
                }
            }
        }
    }

    // --- Crisp 3D mid-converging flap crease & twin bright-blue brushed metallic ridges ---
    if (isDorsalFacing) {
        val pipeW = (radiusPx * 0.068f).coerceIn(1.5f, 3.2f)
        val bevelW = pipeW * 1.30f
        val brushedThinW = (pipeW * 0.24f).coerceIn(0.45f, 0.92f)
        val brushedFineW = (pipeW * 0.16f).coerceIn(0.35f, 0.70f)
        val creasePath = scratch.creasePath
        val flapShadowLine = (if (isDark) Color(0xFF283E66) else Color(0xFF4F6B97)).copy(alpha = alpha * 0.70f)
        val flapLipHighlight = Color.White.copy(alpha = alpha * (if (isDark) 0.46f else 0.62f))

        // Brushed bright-blue anodized color stops (shifts smoothly to molten gold on rocket charge)
        val cDeepBlue = lerp(if (isDark) Color(0xFF1643B8) else Color(0xFF133BA8), Color(0xFFC2410C), glow)
        val cVividBlue = lerp(if (isDark) Color(0xFF2589FF) else Color(0xFF2563EB), hotGold, glow)
        val cBrightCyan = lerp(if (isDark) Color(0xFF57C7FF) else Color(0xFF38BDF8), Color(0xFFFEF08A), glow)
        val cIceGlint = lerp(if (isDark) Color(0xFFE0F2FE) else Color(0xFFBAE6FD), hotCore, glow)
        val cTroughBevel = lerp(if (isDark) Color(0xFF0A1F52) else Color(0xFF102A68), Color(0xFF7C2D12), glow)

        for (sIdx in 0..1) {
            val cv = flapInnerVerts[sIdx]
            // 1. Continuous curved mid-converging flap crease shadow + upper ceramic bevel highlight
            val p0 = Offset(sx[cv[0]], sy[cv[0]])
            val p1 = Offset(sx[cv[1]], sy[cv[1]])
            val p2 = Offset(sx[cv[2]], sy[cv[2]])
            val p3 = Offset(sx[cv[3]], sy[cv[3]])
            val p4 = Offset(sx[cv[4]], sy[cv[4]])
            creasePath.reset()
            creasePath.moveTo(p0.x, p0.y)
            creasePath.quadraticTo(p1.x, p1.y, (p1.x + p2.x) * 0.5f, (p1.y + p2.y) * 0.5f)
            creasePath.quadraticTo(p2.x, p2.y, (p2.x + p3.x) * 0.5f, (p2.y + p3.y) * 0.5f)
            creasePath.quadraticTo(p3.x, p3.y, p4.x, p4.y)
            drawPath(
                path = creasePath,
                color = flapShadowLine,
                style = Stroke(
                    width = (radiusPx * 0.032f).coerceIn(0.75f, 1.55f),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
            drawPath(
                path = creasePath,
                color = flapLipHighlight,
                style = Stroke(
                    width = (radiusPx * 0.012f).coerceIn(0.35f, 0.70f),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // 2. Twin bright-blue brushed metallic spine ridges flanking the deep navy V-trough
            val pTip = Offset(sx[ridgeTipIdx[sIdx]], sy[ridgeTipIdx[sIdx]])
            val pRear = Offset(sx[ridgeRearIdx[sIdx]], sy[ridgeRearIdx[sIdx]])
            val dx = pRear.x - pTip.x
            val dy = pRear.y - pTip.y
            val distSq = dx * dx + dy * dy
            if (distSq < 0.64f) continue
            val len = sqrt(distSq)
            val sign = if (sIdx == 0) -1f else 1f
            var nxOut = -dy / len
            var nyOut = dx / len
            val oppRear = Offset(sx[ridgeRearIdx[1 - sIdx]], sy[ridgeRearIdx[1 - sIdx]])
            if ((pRear.x - oppRear.x) * nxOut + (pRear.y - oppRear.y) * nyOut < 0f) {
                nxOut = -nxOut
                nyOut = -nyOut
            }
            val offInX = -nxOut * pipeW * 0.24f
            val offInY = -nyOut * pipeW * 0.24f
            val offOutX = nxOut * pipeW * 0.26f
            val offOutY = nyOut * pipeW * 0.26f
            val offCenterX = nxOut * pipeW * 0.06f
            val offCenterY = nyOut * pipeW * 0.06f

            // (a) Deep navy bevel base on the trough side keeping the twin rails sharply separated
            drawLine(
                color = cTroughBevel.copy(alpha = alpha * 0.90f),
                start = Offset(pTip.x + offInX * 0.9f, pTip.y + offInY * 0.9f),
                end = Offset(pRear.x + offInX * 0.9f, pRear.y + offInY * 0.9f),
                strokeWidth = bevelW,
                cap = StrokeCap.Round
            )

            // (b) Anisotropic bright-blue anodized metallic main rail body
            val mainBlueBrush = safeLinearGradientStops(
                start = pTip,
                end = pRear,
                0.00f to cDeepBlue.copy(alpha = alpha * 0.92f),
                0.18f to cVividBlue.copy(alpha = alpha),
                0.42f to cBrightCyan.copy(alpha = alpha),
                0.62f to cVividBlue.copy(alpha = alpha),
                0.84f to cBrightCyan.copy(alpha = alpha * (0.94f + glow * 0.06f)),
                1.00f to cDeepBlue.copy(alpha = alpha * 0.96f)
            )
            if (mainBlueBrush != null) {
                drawLine(
                    brush = mainBlueBrush,
                    start = pTip,
                    end = pRear,
                    strokeWidth = pipeW,
                    cap = StrokeCap.Round
                )
            } else {
                drawLine(
                    color = cVividBlue.copy(alpha = alpha),
                    start = pTip,
                    end = pRear,
                    strokeWidth = pipeW,
                    cap = StrokeCap.Round
                )
            }

            // (c) Primary bright-cyan longitudinal brushed sheen streak (亮蓝色拉丝主纹)
            val sStart = Offset(pTip.x + offCenterX, pTip.y + offCenterY)
            val sEnd = Offset(pRear.x + offCenterX, pRear.y + offCenterY)
            val brushedStreak = safeLinearGradientStops(
                start = sStart,
                end = sEnd,
                0.00f to Color.Transparent,
                0.12f to cIceGlint.copy(alpha = alpha * 0.68f),
                0.36f to cBrightCyan.copy(alpha = alpha * 0.88f),
                0.56f to cIceGlint.copy(alpha = alpha * (0.92f + glow * 0.08f)),
                0.78f to cBrightCyan.copy(alpha = alpha * 0.62f),
                0.94f to Color.White.copy(alpha = alpha * (0.85f + glow * 0.15f)),
                1.00f to Color.Transparent
            )
            if (brushedStreak != null) {
                drawLine(
                    brush = brushedStreak,
                    start = sStart,
                    end = sEnd,
                    strokeWidth = brushedThinW,
                    cap = StrokeCap.Round
                )
            }

            // (d) Fine outer silver-blue brushed grain hairline (拉丝细纹)
            val gStart = Offset(pTip.x + offOutX, pTip.y + offOutY)
            val gEnd = Offset(pRear.x + offOutX, pRear.y + offOutY)
            val brushedGrain = safeLinearGradientStops(
                start = gStart,
                end = gEnd,
                0.00f to cDeepBlue.copy(alpha = alpha * 0.35f),
                0.28f to cIceGlint.copy(alpha = alpha * 0.56f),
                0.50f to cDeepBlue.copy(alpha = alpha * 0.40f),
                0.74f to cIceGlint.copy(alpha = alpha * 0.70f),
                1.00f to cBrightCyan.copy(alpha = alpha * 0.30f)
            )
            if (brushedGrain != null) {
                drawLine(
                    brush = brushedGrain,
                    start = gStart,
                    end = gEnd,
                    strokeWidth = brushedFineW,
                    cap = StrokeCap.Round
                )
            }

            // (e) Crisp inner dark-royal micro-groove separating brushed strands
            drawLine(
                color = cDeepBlue.copy(alpha = alpha * 0.48f),
                start = Offset(pTip.x + offInX * 0.55f, pTip.y + offInY * 0.55f),
                end = Offset(pRear.x + offInX * 0.55f, pRear.y + offInY * 0.55f),
                strokeWidth = brushedFineW * 0.8f,
                cap = StrokeCap.Round
            )

            // (f) Sharp rear metallic glint echoing the specular highlight on the folded ridge
            val glintStart = Offset(
                pTip.x + dx * (if (sign > 0f) 0.76f else 0.66f) + offCenterX,
                pTip.y + dy * (if (sign > 0f) 0.76f else 0.66f) + offCenterY
            )
            val glintEnd = Offset(
                pTip.x + dx * (if (sign > 0f) 0.90f else 0.80f) + offCenterX,
                pTip.y + dy * (if (sign > 0f) 0.90f else 0.80f) + offCenterY
            )
            drawLine(
                color = Color.White.copy(alpha = alpha * (if (sign > 0f) 0.90f else 0.62f)),
                start = glintStart,
                end = glintEnd,
                strokeWidth = (brushedThinW * 1.15f).coerceIn(0.6f, 1.35f),
                cap = StrokeCap.Round
            )

            // Crisp outer rounded wingtip bevel rim (boosts silhouette separation in Light Mode)
            if (!isDark) {
                creasePath.reset()
                creasePath.moveTo(sx[cornerRearTop[sIdx][0]], sy[cornerRearTop[sIdx][0]])
                creasePath.lineTo(sx[cornerRearTop[sIdx][1]], sy[cornerRearTop[sIdx][1]])
                creasePath.lineTo(sx[cornerRearTop[sIdx][2]], sy[cornerRearTop[sIdx][2]])
                creasePath.lineTo(sx[cornerRearTop[sIdx][3]], sy[cornerRearTop[sIdx][3]])
                drawPath(
                    path = creasePath,
                    color = lerp(Color(0xFF6B86AE), secondary, 0.2f).copy(alpha = alpha * 0.48f),
                    style = Stroke(
                        width = (radiusPx * 0.024f).coerceIn(0.6f, 1.2f),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
    } else {
        // When inverted/rolled upside down, cleanly accent the center keel spine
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
