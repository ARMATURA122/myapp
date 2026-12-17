package com.apklab.app

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader

class ManifestInfo(
    val pkg: String, val versionName: String, val versionCode: String,
    val minSdk: String, val targetSdk: String,
    val permissions: List<String>, val activities: List<String>,
    val services: List<String>, val receivers: List<String>, val providers: List<String>
)

object ManifestParser {
    private fun XmlPullParser.attr(n: String): String {
        for (i in 0 until attributeCount) if (getAttributeName(i) == n) return getAttributeValue(i)
        return ""
    }

    fun parse(xml: String): ManifestInfo? = try {
        val p = Xml.newPullParser()
        p.setInput(StringReader(xml))
        var pkg = ""; var vn = ""; var vc = ""; var min = ""; var tgt = ""
        val perms = ArrayList<String>()
        val acts = ArrayList<String>()
        val srv = ArrayList<String>()
        val rec = ArrayList<String>()
        val prov = ArrayList<String>()
        var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG) {
                when (p.name) {
                    "manifest" -> { pkg = p.attr("package"); vn = p.attr("android:versionName"); vc = p.attr("android:versionCode") }
                    "uses-sdk" -> { min = p.attr("android:minSdkVersion"); tgt = p.attr("android:targetSdkVersion") }
                    "uses-permission", "uses-permission-sdk-23" -> perms.add(p.attr("android:name"))
                    "activity", "activity-alias" -> acts.add(p.attr("android:name"))
                    "service" -> srv.add(p.attr("android:name"))
                    "receiver" -> rec.add(p.attr("android:name"))
                    "provider" -> prov.add(p.attr("android:name"))
                }
            }
            ev = p.next()
        }
        ManifestInfo(pkg, vn, vc, min, tgt, perms, acts, srv, rec, prov)
    } catch (e: Exception) {
        null
    }
}
