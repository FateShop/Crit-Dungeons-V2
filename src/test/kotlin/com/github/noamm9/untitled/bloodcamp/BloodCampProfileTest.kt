package com.github.noamm9.untitled.bloodcamp

import com.github.noamm9.untitled.bloodcamp.BloodCampController.Point

/** Persistence tests need Gson, but neither a Minecraft instance nor fabricated in-game coordinates. */
fun main() {
    var checks=0
    fun verify(ok:Boolean,message:String) {checks++;check(ok){message}}
    val marks=mapOf(
        "pillar" to BloodCampProfile.Mark(Point(1.125,69.5,2.875),Point(1.5,68.5,2.5),"minecraft:stone_slab",.5,
            anchors=mapOf(Point(2.5,70.5,3.5) to "minecraft:stone")),
        "ice" to BloodCampProfile.Mark(Point(.6,0.0,.8),direction=true),
        "gyro" to BloodCampProfile.Mark(Point(5.125,69.0,6.875))
    )
    val profile=BloodCampProfile("synthetic-persistence-fixture",marks)
    val restored=BloodCampProfile.parse(profile.json())
    verify(restored==profile,"versioned profile roundtrip retains fractions, support metadata and direction type")
    verify(restored?.points?.keys==marks.keys,"partial recording retains only actual points, not invented defaults")
    for(text in listOf("", "{}", "[]", "not-json", profile.json().replace("\"version\":2","\"version\":3"),
        profile.json().replace("1.125","\"NaN\""),profile.json().replace("\"pillar\"","\"invalid-point\""),
        profile.json().replace("[5.125,69.0,6.875]","[5.125]"))) {
        verify(BloodCampProfile.parse(text)==null,"malformed/incompatible profile fails closed: $text")
    }
    val edited=profile.copy(points=profile.points+("gyro" to BloodCampProfile.Mark(Point(8.25,70.0,4.5))))
    verify(edited.points["pillar"]==marks["pillar"],"replacing one action target preserves other recorded points")
    verify(BloodCampProfile.parse(edited.json())==edited,"replacement survives persistence")
    val legacy=BloodCampProfile.parse(profile.json().replace("\"version\":2","\"version\":1"))!!
    verify(legacy.points.values.all {it.frameVersion==1},"legacy coordinates remain explicitly marked, never silently reinterpreted")
    verify(legacy.points["pillar"]?.point==marks["pillar"]?.point,"legacy user positions retained exactly")
    val partialUpgrade=legacy.copy(points=legacy.points+("pillar" to marks.getValue("pillar")))
    val savedUpgrade=BloodCampProfile.parse(partialUpgrade.json())!!
    verify(savedUpgrade.points["pillar"]?.frameVersion==2&&savedUpgrade.points["gyro"]?.frameVersion==1,"re-recording one point does not silently upgrade the others")
    verify(savedUpgrade==partialUpgrade,"mixed legacy and re-recorded points survive restart")
    verify(BloodCampProfile.parse(profile.json().replace("\"frameVersion\":2","\"frameVersion\":8"))==null,"unknown point frames fail closed")
    val numbered=profile.copy(points=profile.points+mapOf(
        "combat-1" to BloodCampProfile.Mark(Point(1.5,69.0,2.5),Point(1.5,68.5,2.5),"minecraft:stone",1.0),
        "combat-16" to BloodCampProfile.Mark(Point(5.5,69.0,6.5),Point(5.5,68.5,6.5),"minecraft:stone",1.0)))
    verify(BloodCampProfile.parse(numbered.json())==numbered,"Numbered combat points persist with exact room-relative supports");
    verify(BloodCampProfile.combatNames.size==16&&"combat-1" in BloodCampProfile.standing&&"combat-16" in BloodCampProfile.standing,"All combat points are supported landing positions");
    verify(!BloodCampProfile.active("gyro")&&!BloodCampProfile.active("ice")&&!BloodCampProfile.active("gap"),"Old wand marks are retained as inactive legacy data");
    verify(BloodCampProfile.parse(numbered.json().replace("combat-16","combat-17"))==null,"Out-of-range numbered points are rejected");
    verify(BloodCampProfile.required==listOf("pillar","portal-wait","portal-entry","combat-1"),"Gyro/Ice/gap recordings are no longer required");
    println("Blood Camp profile: $checks persistence/malformed-data checks passed")
}
