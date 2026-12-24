/**
 * BackupRulesTest.kt (Rayner)
 *
 * Purpose: Checks that nothing LodgeIt keeps on a phone is backed up or copied to another phone:
 * chats and bookings saved for offline use, and the ID that says which phone is trusted.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * @author Rayner Dcunha
 */
class BackupRulesTest {
    private val everything = setOf("root", "file", "database", "sharedpref", "external", "device_root", "device_file", "device_database", "device_sharedpref")

    private fun parse(path: String): Element =
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/$path")).documentElement

    private fun excluded(rules: Element): Set<String> {
        assertEquals("nothing is included", 0, rules.getElementsByTagName("include").length)
        val nodes = rules.getElementsByTagName("exclude")
        return (0 until nodes.length).map { nodes.item(it) as Element }.filter { it.getAttribute("path") == "." }.map { it.getAttribute("domain") }.toSet()
    }

    @Test fun backup_isOff() {
        val app = parse("AndroidManifest.xml").getElementsByTagName("application").item(0) as Element
        assertEquals("false", app.getAttribute("android:allowBackup"))
        assertEquals("@xml/data_extraction_rules", app.getAttribute("android:dataExtractionRules"))
    }

    @Test fun android12AndNewer_copiesNothingToTheCloudOrANewPhone() {
        val rules = parse("res/xml/data_extraction_rules.xml")
        listOf("cloud-backup", "device-transfer").forEach { kind ->
            val section = rules.getElementsByTagName(kind).item(0) as Element
            assertTrue("$kind leaves out ${everything - excluded(section)}", excluded(section).containsAll(everything))
        }
    }

    @Test fun olderAndroid_backsUpNothing() {
        assertTrue(excluded(parse("res/xml/backup_rules.xml")).containsAll(everything))
    }
}
