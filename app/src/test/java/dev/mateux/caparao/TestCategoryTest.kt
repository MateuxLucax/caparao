package dev.mateux.caparao

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class TestCategoryTest {
    @Test
    fun everyRobolectricClassIsExcludedFromTheQuickLoop() {
        val missing = File("src/test/java").walkTopDown()
            .filter { it.extension == "kt" }
            .flatMap { file ->
                val lines = file.readLines()
                lines.indices
                    .filter { lines[it].trimStart().startsWith("@RunWith(") }
                    .filterNot { index -> lines.subList(maxOf(0, index - 3), index).any { it.trimStart().startsWith("@Category(RobolectricTest::class)") } }
                    .map { "${file.path}:${it + 1}" }
            }
            .toList()
        assertEquals("add @Category(RobolectricTest::class) next to @RunWith", emptyList<String>(), missing)
    }
}
