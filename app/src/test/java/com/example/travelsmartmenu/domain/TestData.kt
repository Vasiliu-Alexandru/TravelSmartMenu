package com.example.travelsmartmenu.domain

import java.io.File
import java.sql.DriverManager

/** Loads the real bundled data (app/src/main/assets) so tests exercise what ships in the app. */
object TestData {
    private val assets = File("src/main/assets")

    val text: ChineseText by lazy { ChineseText.fromPairs(File(assets, "t2s.txt").readText()) }

    private val connection by lazy {
        Class.forName("org.sqlite.JDBC")
        DriverManager.getConnection("jdbc:sqlite:" + File(assets, "dishes.db").absolutePath)
    }

    val parts: List<NamePart> by lazy {
        val rs = connection.createStatement()
            .executeQuery("SELECT term, kind, meaning, flavours, allergens, diet, region_hint, category FROM name_part")
        buildList {
            while (rs.next()) add(
                NamePart(
                    term = rs.getString(1),
                    kind = PartKind.valueOf(rs.getString(2)),
                    meaning = rs.getString(3),
                    flavours = FlavourProfile.parse(rs.getString(4)),
                    allergens = parseCodes(rs.getString(5)),
                    diet = parseCodes(rs.getString(6)),
                    regionHint = rs.getString(7),
                    category = DishCategory.of(rs.getString(8)),
                )
            )
        }
    }

    val aliases: Map<String, Int> by lazy {
        val rs = connection.createStatement().executeQuery(
            "SELECT a.name, a.dish_id FROM dish_alias a JOIN dish d ON d.id = a.dish_id WHERE d.is_chinese = 1"
        )
        buildMap { while (rs.next()) put(rs.getString(1), rs.getInt(2)) }
    }

    val curatedIds: Set<Int> by lazy {
        val rs = connection.createStatement().executeQuery("SELECT id FROM dish WHERE curated = 1")
        buildSet { while (rs.next()) add(rs.getInt(1)) }
    }

    fun dishName(id: Int): String {
        val st = connection.prepareStatement("SELECT name_zh FROM dish WHERE id = ?")
        st.setInt(1, id)
        val rs = st.executeQuery()
        return if (rs.next()) rs.getString(1) else "?"
    }

    val knowledge: DishKnowledge by lazy { DishKnowledge(text, aliases, curatedIds, parts) }
}
