@file:OptIn(kotlin.ExperimentalUnsignedTypes::class)

package de.jonte.chameleon.protocol

const val LF_POLY_ODD: UInt = 0x29CE5Cu
const val LF_POLY_EVEN: UInt = 0x870804u

fun bit(num: UInt, index: UInt): UInt = (num shr index.toInt()) and 1u
fun bebit(num: UInt, index: UInt): UInt = bit(num, index xor 24u)
fun bitBigInt(x: ULong, n: Int): UInt = ((x shr n) and 1uL).toUInt()

fun evenParity32(x: UInt): UInt {
    var v = x
    v = v xor (v shr 16)
    v = v xor (v shr 8)
    return (oddByteParity[(v and 0xFFu).toInt()] xor 1).toUInt()
}

fun swapEndian(x: UInt): UInt {
    var v = x
    v = ((v shr 8) and 0x00FF00FFu) or ((v and 0x00FF00FFu) shl 8)
    v = (v shr 16) or (v shl 16)
    return v
}

fun prngSuccessor(x: UInt, n: Int): UInt {
    var v = swapEndian(x)
    var count = n
    while (count-- > 0) {
        v = (v shr 1) or (((v shr 16) xor (v shr 18) xor (v shr 19) xor (v shr 21)) shl 31)
    }
    return swapEndian(v)
}

val oddByteParity: IntArray = intArrayOf(
    1,0,0,1,0,1,1,0,0,1,1,0,1,0,0,1,
    0,1,1,0,1,0,0,1,1,0,0,1,0,1,1,0,
    0,1,1,0,1,0,0,1,1,0,0,1,0,1,1,0,
    1,0,0,1,0,1,1,0,0,1,1,0,1,0,0,1,
    0,1,1,0,1,0,0,1,1,0,0,1,0,1,1,0,
    1,0,0,1,0,1,1,0,0,1,1,0,1,0,0,1,
    1,0,0,1,0,1,1,0,0,1,1,0,1,0,0,1,
    0,1,1,0,1,0,0,1,1,0,0,1,0,1,1,0,
    0,1,1,0,1,0,0,1,1,0,0,1,0,1,1,0,
    1,0,0,1,0,1,1,0,0,1,1,0,1,0,0,1,
    1,0,0,1,0,1,1,0,0,1,1,0,1,0,0,1,
    0,1,1,0,1,0,0,1,1,0,0,1,0,1,1,0,
    1,0,0,1,0,1,1,0,0,1,1,0,1,0,0,1,
    0,1,1,0,1,0,0,1,1,0,0,1,0,1,1,0,
    0,1,1,0,1,0,0,1,1,0,0,1,0,1,1,0,
    1,0,0,1,0,1,1,0,0,1,1,0,1,0,0,1
)

private val FILTER_LUT = IntArray(0x8000)
private fun filterInternal(x: UInt): UInt {
    var f = ((0xF22C0 shr (x and 0xFu).toInt()) and 0x10)
    f = f or ((0x6C9C0 shr ((x shr 4) and 0xFu).toInt()) and 0x8)
    f = f or ((0x3C8B0 shr ((x shr 8) and 0xFu).toInt()) and 0x4)
    f = f or ((0x1E458 shr ((x shr 12) and 0xFu).toInt()) and 0x2)
    f = f or ((0x0D938 shr ((x shr 16) and 0xFu).toInt()) and 0x1)
    return bit(0xEC57E80Au, f.toUInt())
}

private val FILTER_LUT_INIT: IntArray = IntArray(0x8000).also { lut ->
    for (i in 0 until 0x100000) {
        val b = filterInternal(i.toUInt())
        lut[i shr 5] = lut[i shr 5] or (b.toInt() shl (i and 31))
    }
}

fun filter(x: UInt): UInt {
    val i = x and 0xFFFFFu
    return bit(FILTER_LUT_INIT[(i shr 5).toInt()].toUInt(), (i and 31u))
}

fun binsearch(data: UIntArray, start: Int, stop: Int): Int {
    var s = start
    var e = stop
    val value = data[e] and 0xFF000000u
    while (s != e) {
        val mid = (e - s) shr 1
        if ((data[s + mid] xor 0x80000000u) > (value xor 0x80000000u)) e = s + mid
        else s += mid + 1
    }
    return s
}

fun quicksort(data: UIntArray, start: Int, stop: Int) {
    if (start + 1 > stop) return
    var it = start + 1
    var rit = stop
    while (it < rit) {
        if ((data[it] xor 0x80000000u) <= (data[start] xor 0x80000000u)) it++
        else if ((data[rit] xor 0x80000000u) > (data[start] xor 0x80000000u)) rit--
        else {
            val t = data[it]; data[it] = data[rit]; data[rit] = t
        }
    }
    if ((data[rit] xor 0x80000000u) >= (data[start] xor 0x80000000u)) rit--
    if (rit != start) {
        val t = data[rit]; data[rit] = data[start]; data[start] = t
    }
    quicksort(data, start, rit - 1)
    quicksort(data, rit + 1, stop)
}

fun extendTableSimple(tbl: UIntArray, size: Int, bitVal: UInt): Int {
    var i = 0
    var sz = size
    tbl[i] = tbl[i] shl 1
    while (i <= sz) {
        val iFilter = filter(tbl[i])
        if ((iFilter xor filter(tbl[i] or 1u)) != 0u) {
            tbl[i] = tbl[i] or (iFilter xor bitVal)
        } else if (iFilter == bitVal) {
            tbl[++sz] = tbl[++i]
            tbl[i] = tbl[i - 1] or 1u
        } else {
            tbl[i--] = tbl[sz--]
        }
        i++
        if (i <= sz) tbl[i] = tbl[i] shl 1
    }
    return sz
}

fun extendTable(data: UIntArray, tblStart: Int, size: Int, bitVal: UInt, m1: UInt, m2: UInt, input: UInt): Int {
    var sz = size
    val inShifted = input shl 24
    data[tblStart] = data[tblStart] shl 1
    var i = tblStart
    while (i <= sz) {
        val iFilter = filter(data[i])
        if ((iFilter xor filter(data[i] or 1u)) != 0u) {
            data[i] = data[i] or (iFilter xor bitVal)
            var p = data[i] shr 25
            p = (p shl 1) or evenParity32(data[i] and m1).toUInt()
            p = (p shl 1) or evenParity32(data[i] and m2).toUInt()
            data[i] = (p shl 24) or (data[i] and 0xFFFFFFu)
            data[i] = data[i] xor inShifted
        } else if (iFilter == bitVal) {
            data[++sz] = data[i + 1]
            data[i + 1] = data[i] or 1u
            var p = data[i] shr 25
            p = (p shl 1) or evenParity32(data[i] and m1).toUInt()
            p = (p shl 1) or evenParity32(data[i] and m2).toUInt()
            data[i] = (p shl 24) or (data[i] and 0xFFFFFFu)
            data[i] = data[i] xor inShifted
            i++
            p = data[i] shr 25
            p = (p shl 1) or evenParity32(data[i] and m1).toUInt()
            p = (p shl 1) or evenParity32(data[i] and m2).toUInt()
            data[i] = (p shl 24) or (data[i] and 0xFFFFFFu)
            data[i] = data[i] xor inShifted
        } else {
            data[i--] = data[sz--]
        }
        i++
        if (i <= sz) data[i] = data[i] shl 1
    }
    return sz
}

class Crypto1State(var odd: UInt = 0u, var even: UInt = 0u) {
    val lfsr: ULong
        get() {
            var l = 0uL
            for (i in 23 downTo 0) {
                l = (l shl 1) or bit(odd, (i xor 3).toUInt()).toULong()
                l = (l shl 1) or bit(even, (i xor 3).toUInt()).toULong()
            }
            return l
        }
    val peekCrypto1Bit: UInt get() = filter(odd)

    fun bit(input: UInt = 0u, isEncrypted: Boolean = false): UInt {
        val ret = peekCrypto1Bit
        val feedin = (ret and (if (isEncrypted) 1u else 0u)) xor (if (input != 0u) 1u else 0u) xor (LF_POLY_ODD and odd) xor (LF_POLY_EVEN and even)
        val newOdd = ((even shl 1) or evenParity32(feedin))
        val newEven = odd
        odd = newOdd
        even = newEven
        return ret
    }
    fun byte(input: UInt = 0u, isEncrypted: Boolean = false): UInt {
        var ret = 0u
        for (i in 0..7) ret = ret or (bit(bit(input, i.toUInt()), isEncrypted) shl i)
        return ret
    }
    fun word(input: UInt = 0u, isEncrypted: Boolean = false): UInt {
        var ret = 0u
        for (i in 0..31) ret = ret or (bit(bebit(input, i.toUInt()), isEncrypted) shl (i xor 24))
        return ret
    }
    fun rollbackBit(input: UInt = 0u, isEncrypted: Boolean = false): UInt {
        val oldOdd = odd
        val oldEven = even
        even = oldOdd and 0x00FFFFFFu
        odd = oldEven
        val ret = peekCrypto1Bit
        val shifted = even shr 1
        val out = (even and 1u) xor (LF_POLY_EVEN and shifted) xor (LF_POLY_ODD and odd) xor (if (input != 0u) 1u else 0u) xor (ret and (if (isEncrypted) 1u else 0u))
        even = shifted or (evenParity32(out) shl 23)
        return ret
    }
    fun rollbackByte(input: UInt = 0u, isEncrypted: Boolean = false): UInt {
        var ret = 0u
        for (i in 7 downTo 0) ret = ret or (rollbackBit(bit(input, i.toUInt()), isEncrypted) shl i)
        return ret
    }
    fun rollbackWord(input: UInt = 0u, isEncrypted: Boolean = false): UInt {
        var ret = 0u
        for (i in 31 downTo 0) ret = ret or (rollbackBit(bebit(input, i.toUInt()), isEncrypted) shl (i xor 24))
        return ret
    }

    companion object {
        fun fromKey(key: ULong): Crypto1State {
            var odd = 0u
            var even = 0u
            var i = 47
            while (i > 0) {
                odd = (odd shl 1) or bitBigInt(key, (i - 1) xor 7).toUInt()
                even = (even shl 1) or bitBigInt(key, i xor 7).toUInt()
                i -= 2
            }
            return Crypto1State(odd, even)
        }
    }
}

// recovery helpers
fun lfsrRecovery32(ks2: UInt, input: UInt): Array<Crypto1State> {
    val statelist = Array(0x40000) { Crypto1State() }
    val odd = UIntArray(0x200000)
    val even = UIntArray(0x200000)
    var stl = 0
    var oddHead = 0
    var oddTail = -1
    var oks = 0u
    var evenHead = 0
    var evenTail = -1
    var eks = 0u

    for (i in 31 downTo 0 step 2) oks = (oks shl 1) or bebit(ks2, i.toUInt())
    for (i in 30 downTo 0 step 2) eks = (eks shl 1) or bebit(ks2, i.toUInt())

    statelist[stl].odd = 0u; statelist[stl].even = 0u

    for (i in 0x100000 downTo 0) {
        if (filter(i.toUInt()) == (oks and 1u)) odd[++oddTail] = i.toUInt()
        if (filter(i.toUInt()) == (eks and 1u)) even[++evenTail] = i.toUInt()
    }
    for (i in 0..3) {
        oks = oks shr 1
        oddTail = extendTableSimple(odd, oddTail, oks and 1u)
        eks = eks shr 1
        evenTail = extendTableSimple(even, evenTail, eks and 1u)
    }

    var inputV = (input shr 16 and 0xFFu) or (input shl 16) or (input and 0xFF00u)
    fun recover(oddArr: UIntArray, oHead: Int, oTailIn: Int, oksIn: UInt, evenArr: UIntArray, eHead: Int, eTailIn: Int, eksIn: UInt, rem: Int, sl: Array<Crypto1State>, sIn: Int, inputIn: UInt): Int {
        var oT = oTailIn
        var eT = eTailIn
        var oksV = oksIn
        var eksV = eksIn
        var remV = rem
        var s = sIn
        var inputL = inputIn
        if (remV == -1) {
            for (e in eHead..eT) {
                evenArr[e] = (evenArr[e] shl 1) xor evenParity32(evenArr[e] and LF_POLY_EVEN) xor (if ((inputL and 4u) != 0u) 1u else 0u)
                for (o in oHead..oT) {
                    sl[s].even = oddArr[o]
                    sl[s].odd = evenArr[e] xor evenParity32(oddArr[o] and LF_POLY_ODD)
                    if (s + 1 < sl.size) { sl[s+1].odd = 0u; sl[s+1].even = 0u }
                    s++
                }
            }
            return s
        }
        var i = 0
        while (i < 4 && remV-- != 0) {
            oksV = oksV shr 1
            eksV = eksV shr 1
            inputL = inputL shr 2
            oT = extendTable(oddArr, oHead, oT, oksV and 1u, (LF_POLY_EVEN shl 1) or 1u, LF_POLY_ODD shl 1, 0u)
            if (oHead > oT) return s
            eT = extendTable(evenArr, eHead, eT, eksV and 1u, LF_POLY_ODD, (LF_POLY_EVEN shl 1) or 1u, inputL and 3u)
            if (eHead > eT) return s
            i++
        }
        quicksort(oddArr, oHead, oT)
        quicksort(evenArr, eHead, eT)
        while (oT >= oHead && eT >= eHead) {
            if (((oddArr[oT] xor evenArr[eT]) shr 24) == 0u) {
                val o = oT
                val e = eT
                oT = binsearch(oddArr, oHead, oT)
                eT = binsearch(evenArr, eHead, eT)
                s = recover(oddArr, oT, o, oksV, evenArr, eT, e, eksV, remV, sl, s, inputL)
                oT--
                eT--
            } else if ((oddArr[oT] xor 0x80000000u) > (evenArr[eT] xor 0x80000000u)) {
                oT = binsearch(oddArr, oHead, oT) - 1
            } else {
                eT = binsearch(evenArr, eHead, eT) - 1
            }
        }
        return s
    }

    recover(odd, oddHead, oddTail, oks, even, evenHead, evenTail, eks, 11, statelist, 0, inputV shl 1)
    return statelist
}

fun lfsrRecovery64(ks2: UInt, ks3: UInt): List<Crypto1State> {
    val oks = UIntArray(32)
    val eks = UIntArray(32)
    val hi = UIntArray(32)
    val table = UIntArray(0x10000)
    val statelist = mutableListOf<Crypto1State>()
    var win = 0u
    var low = 0u

    for (i in 30 downTo 0 step 2) {
        oks[i shr 1] = bebit(ks2, i.toUInt())
        oks[16 + (i shr 1)] = bebit(ks3, i.toUInt())
    }
    for (i in 31 downTo 0 step 2) {
        eks[i shr 1] = bebit(ks2, i.toUInt())
        eks[16 + (i shr 1)] = bebit(ks3, i.toUInt())
    }
    val S1 = intArrayOf(0x62141,0x310A0,0x18850,0x0C428,0x06214,0x0310A,0x85E30,0xC69AD,0x634D6,0xB5CDE,0xDE8DA,0x6F46D,0xB3C83,0x59E41,0xA8995,0xD027F,0x6813F,0x3409F,0x9E6FA)
    val S2 = intArrayOf(0x3A557B00.toInt(),0x5D2ABD80.toInt(),0x2E955EC0.toInt(),0x174AAF60.toInt(),0x0BA557B0.toInt(),0x05D2ABD8.toInt(),0x0449DE68.toInt(),0x048464B0.toInt(),0x42423258.toInt(),0x278192A8.toInt(),0x156042D0.toInt(),0x0AB02168.toInt(),0x43F89B30.toInt(),0x61FC4D98.toInt(),0x765EAD48.toInt(),0x7D8FDD20.toInt(),0x7EC7EE90.toInt(),0x7F63F748.toInt(),0x79117020.toInt())
    val T1 = intArrayOf(0x4F37D,0x279BE,0x97A6A,0x4BD35,0x25E9A,0x12F4D,0x097A6,0x80D66,0xC4006,0x62003,0xB56B4,0x5AB5A,0xA9318,0xD0F39,0x6879C,0xB057B,0x582BD,0x2C15E,0x160AF,0x8F6E2,0xC3DC4,0xE5857,0x72C2B,0x39615,0x98DBF,0xC806A,0xE0680,0x70340,0x381A0,0x98665,0x4C332,0xA272C)
    val T2 = intArrayOf(0x3C88B810.toInt(),0x5E445C08.toInt(),0x2982A580.toInt(),0x14C152C0.toInt(),0x4A60A960.toInt(),0x253054B0.toInt(),0x52982A58.toInt(),0x2FEC9EA8.toInt(),0x1156C4D0.toInt(),0x08AB6268.toInt(),0x42F53AB0.toInt(),0x217A9D58.toInt(),0x161DC528.toInt(),0x0DAE6910.toInt(),0x46D73488.toInt(),0x25CB11C0.toInt(),0x52E588E0.toInt(),0x6972C470.toInt(),0x34B96238.toInt(),0x5CFC3A98.toInt(),0x28DE96C8.toInt(),0x12CFC0E0.toInt(),0x4967E070.toInt(),0x64B3F038.toInt(),0x74F97398.toInt(),0x7CDC3248.toInt(),0x38CE92A0.toInt(),0x1C674950.toInt(),0x0E33A4A8.toInt(),0x01B959D0.toInt(),0x40DCACE8.toInt(),0x26CEDDF0.toInt())
    val C1 = intArrayOf(0x846B5,0x4235A,0x211AD)
    val C2 = intArrayOf(0x1A822E0,0x21A822E0.toInt(),0x21A822E0.toInt())

    for (i in 0xFFFFF downTo 0) {
        if (filter(i.toUInt()) != oks[0].toUInt()) continue
        var tail = 0
        table[tail] = i.toUInt()
        var j = 1
        var ok = true
        while (tail >= 0 && j < 29) {
            tail = extendTableSimple(table, tail, oks[j].toUInt())
            j++
            if (tail < 0) { ok = false; break }
        }
        if (!ok) continue
        low = 0u
        for (j in 0..18) low = (low shl 1) or evenParity32(i.toUInt() and S1[j].toUInt())
        for (j in 0..31) hi[j] = evenParity32(i.toUInt() and T1[j].toUInt())
        while (tail >= 0) {
            var needContinue = false
            for (j in 0..2) {
                table[tail] = table[tail] shl 1
                table[tail] = table[tail] or evenParity32((i.toUInt() and C1[j].toUInt()) xor (table[tail] and C2[j].toUInt()))
                if (filter(table[tail]) != oks[29 + j].toUInt()) { needContinue = true; break }
            }
            if (needContinue) { tail--; continue }
            win = 0u
            for (j in 0..18) win = (win shl 1) or evenParity32(table[tail] and S2[j].toUInt())
            win = win xor low
            for (j in 0..31) {
                win = (win shl 1) xor hi[j] xor evenParity32(table[tail] and T2[j].toUInt())
                if (filter(win) != eks[j].toUInt()) { needContinue = true; break }
            }
            if (needContinue) { tail--; continue }
            table[tail] = (table[tail] shl 1) or evenParity32(LF_POLY_EVEN and table[tail])
            statelist.add(Crypto1State(table[tail] xor evenParity32(LF_POLY_ODD and win), win))
            tail--
        }
    }
    return statelist
}

fun recovery32(uid: UInt, chal: UInt, rchal: UInt, rresp: UInt, chal2: UInt, rchal2: UInt, rresp2: UInt): ULong {
    val s = lfsrRecovery32(rresp xor prngSuccessor(chal, 64), 0u)
    var t = 0
    while (t < s.size && (s[t].odd != 0u || s[t].even != 0u)) {
        s[t].rollbackWord()
        s[t].rollbackWord(rchal, true)
        s[t].rollbackWord(uid xor chal)
        val key = s[t].lfsr
        s[t].word(uid xor chal2)
        s[t].word(rchal2, true)
        if (rresp2 == (s[t].word() xor prngSuccessor(chal2, 64))) return key
        t++
    }
    return 0uL
}

fun recovery64(uid: UInt, chal: UInt, rchal: UInt, rresp: UInt, tresp: UInt): ULong {
    val ks2 = rresp xor prngSuccessor(chal, 64)
    val ks3 = tresp xor prngSuccessor(chal, 96)
    val s = lfsrRecovery64(ks2, ks3)
    if (s.isEmpty()) return 0uL
    val st = s[0]
    st.rollbackWord()
    st.rollbackWord()
    st.rollbackWord(rchal, true)
    st.rollbackWord(uid xor chal)
    return st.lfsr
}

fun recoveryNested(uid: UInt, chal: UInt, encChal: UInt, rchal: UInt, rresp: UInt): ULong {
    val ar = prngSuccessor(chal, 64)
    val ks0 = encChal xor chal
    val ks2 = rresp xor ar
    val s = lfsrRecovery32(ks0, uid xor chal)
    var t = 0
    while (t < s.size && (s[t].odd != 0u || s[t].even != 0u)) {
        s[t].word(rchal, true)
        if (ks2 == s[t].word()) {
            s[t].rollbackWord()
            s[t].rollbackWord(rchal, true)
            s[t].rollbackWord(uid xor chal)
            return s[t].lfsr
        }
        t++
    }
    return 0uL
}
