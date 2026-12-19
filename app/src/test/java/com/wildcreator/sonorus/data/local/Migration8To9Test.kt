package com.wildcreator.sonorus.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.sql.DriverManager

/** v8 -> v9：providers 加 appUrl，老提供商保持 null（不发归因头） */
class Migration8To9Test {
    @Test
    fun 迁移增加appUrl列且保留旧提供商() {
        Class.forName("org.sqlite.JDBC")
        DriverManager.getConnection("jdbc:sqlite::memory:").use { conn ->
            conn.createStatement().use { st ->
                st.executeUpdate(
                    """
                    CREATE TABLE providers (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        baseUrl TEXT NOT NULL,
                        protocol TEXT NOT NULL,
                        enabled INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                st.executeUpdate(
                    "INSERT INTO providers (name,baseUrl,protocol,enabled,createdAt) " +
                        "VALUES ('OpenAI','https://api.openai.com/v1','OPENAI',1,1)"
                )
                st.executeUpdate(AppDatabase.MIGRATION_8_9_SQL)
                st.executeQuery("SELECT name, appUrl FROM providers").use { rs ->
                    rs.next()
                    assertEquals("OpenAI", rs.getString(1))
                    assertNull(rs.getString(2))
                }
                // 新列可写：模拟带归因的提供商落库
                st.executeUpdate("UPDATE providers SET appUrl = 'app://sonorus' WHERE id = 1")
                st.executeQuery("SELECT appUrl FROM providers WHERE id = 1").use { rs ->
                    rs.next()
                    assertEquals("app://sonorus", rs.getString(1))
                }
            }
        }
    }
}
