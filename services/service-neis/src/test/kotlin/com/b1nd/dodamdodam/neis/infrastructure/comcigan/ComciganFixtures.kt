package com.b1nd.dodamdodam.neis.infrastructure.comcigan

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ObjectNode
import java.nio.charset.Charset
import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

internal object ComciganFixtures {
    val mapper = ObjectMapper()
    private val key = ByteArray(32) { 0x11 }
    private val textKey = byteArrayOf(65, 66, 67)
    const val MARKER = "7311"
    val script = """
        window.__HourRequestToken='test-token';
        function P3Ds(sc, success) {var s7='83845l'+encodeURIComponent(sc);return $.ajax({url:'./900886', method:Qa, data:encodeURIComponent(btoa(s7+'_$MARKER'))});}
        function g1A5(sc, sc2, da1, r, success) {var s7=sc+sc2,s8=s7+'_'+da1;return $.ajax({url:'./900886', method:Qa, data:btoa(s8+'_'+r+'_$MARKER')});}
        KM9Y('83044_',sc,1,'0');
        mGk3=Z1Jv(자료.NNO188[학년][반][요일][교시]);Gj9x=Z1Jv(자료.BVX156[학년][반][요일][교시]);
        var ma=baSplit(Gj9x,mGk3,자료.변경알림);
        성명=V8Wo(자료.OJE117[th]);과목명=Dm0z(자료.QIX136[sb]);
        $('#nal').empty().append(일자설정하기(S6jK.IAB116,r2));p+=요일출력하기(b1yv(자료.UWJ108));
        var k=6347;var r=Math.floor(data[i][0]/k)+2;
        function b1yv(data) {var a1=String.fromCharCode(65,66,67);var a2=atob(data);}
        var key=(function(a){return a[2]+a[1]+a[3]+a[0];})(['1111111111111111','1111111111111111','1111111111111111','1111111111111111']);
    """.trimIndent()
    val html get() = "<html><script>${pack(pack(script))}</script></html>"

    fun pack(value: String): String {
        val encoded = value.mapIndexed { i, c -> "%04X".format(c.code xor ((83 + i * 13) and 255)) }.joinToString("")
        return "/* hour-obfuscated-v2 */(function(a,k){/* deliberately never executed */})([[0,\"$encoded\"],[1,\"\"]],83);"
    }

    fun text(value: String): String {
        val bytes = value.toByteArray(Charset.forName("EUC-KR"))
        return Base64.getEncoder().encodeToString(ByteArray(bytes.size) { (bytes[it].toInt() xor textKey[it % textKey.size].toInt()).toByte() })
    }

    fun response(value: Any): String {
        val iv = ByteArray(16) { 7 }
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        val encrypted = cipher.doFinal(mapper.writeValueAsBytes(value))
        val prefix = "$MARKER:${Base64.getEncoder().encodeToString(iv)}:${Base64.getEncoder().encodeToString(encrypted)}"
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(MessageDigest.getInstance("SHA-256").digest(key), "HmacSHA256"))
        return "$prefix:${Base64.getEncoder().encodeToString(mac.doFinal(prefix.toByteArray()))}\u0000"
    }

    fun schools() = mapOf("학교검색" to listOf(
        listOf(0, text("안내"), text("학교명 안내")),
        listOf(12694, text("대구"), text("다른학교"), text("unused"), text("11111")),
        listOf(12694, text("대구"), text("대구소프트웨어고등학교"), text("unused"), text("20999")),
    ))

    fun timetable(start: String = "2026-11-09"): ObjectNode {
        val daily = MutableList(4) { MutableList(5) { MutableList(6) { MutableList<Any>(9) { 0 } } } }
        val original = MutableList(4) { MutableList(5) { MutableList(6) { MutableList<Any>(9) { 0 } } } }
        daily[2][3][1][1] = ">120123"
        daily[2][3][1][2] = 1000120123 // grouped subject 120, three-digit teacher 123
        original[2][3][1][1] = 120123 // explicit change still applies when values match
        original[2][3][1][2] = 120001 // no explicit change marker
        daily[1][1][1][1] = 120123 // keep another class distinguishable
        val subjects = MutableList(121) { "" }.apply { this[120] = text("웹프") }
        val teachers = MutableList(124) { "" }.apply { this[123] = text("김경*") }
        return mapper.valueToTree(mapOf(
            "BVX156" to daily, "NNO188" to original, "QIX136" to subjects, "OJE117" to teachers,
            "UWJ108" to text(start), "분리" to 1000, "변경알림" to 1,
            "IAB116" to listOf(listOf(1, text("26-11-09 ~ 26-11-14")), listOf(2, text("26-11-16 ~ 26-11-21"))),
        ))
    }
}
