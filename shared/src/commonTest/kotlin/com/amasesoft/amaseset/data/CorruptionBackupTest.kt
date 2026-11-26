package com.amasesoft.amaseset.data

import okio.FileSystem
import okio.Path.Companion.toPath
import com.amasesoft.amaseset.domain.WorkoutConfig
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

class CorruptionBackupTest {

    @Test
    fun corruptedFileIsCopiedToBak() {
        val fs = FileSystem.SYSTEM
        val dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "tabata-test-${Random.nextLong().toULong()}"
        fs.createDirectories(dir)
        try {
            val file = dir / "workouts.json"
            fs.write(file) { writeUtf8("{not json") }
            backupCorruptedFile(file, fs)
            assertEquals("{not json", fs.read("$file.bak".toPath()) { readUtf8() })
            // A second corruption overwrites the previous backup.
            fs.write(file) { writeUtf8("again") }
            backupCorruptedFile(file, fs)
            assertEquals("again", fs.read("$file.bak".toPath()) { readUtf8() })
        } finally {
            fs.deleteRecursively(dir)
        }
    }

    @Test
    fun aCorruptedWorkoutsFileNeverReusesTheLostIds() = runTest {
        val fs = FileSystem.SYSTEM
        val dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "amaseset-test-${Random.nextLong().toULong()}"
        fs.createDirectories(dir)
        try {
            fs.write(dir / "workouts.json") { writeUtf8("{not json") }
            val now = 1_764_000_000_000L
            val dataStore = createJsonDataStore(
                dir.toString(),
                "workouts.json",
                WorkoutStore.serializer(),
                WorkoutStore(),
                onCorruption = { WorkoutStore.afterCorruption(now) },
            )
            assertEquals(now, dataStore.data.first().nextId)
            val created = dataStore.updateData { it.create("Tabata", "", WorkoutConfig.Default, 0).first }
            // Far above the ids 1, 2, ... that gym.json may still link to.
            assertEquals(now, created.workouts.single().id)
            assertEquals("{not json", fs.read(dir / "workouts.json.bak") { readUtf8() })

            // A missing file is a first launch: ids start from 1.
            val fresh = createJsonDataStore(
                dir.toString(),
                "other.json",
                WorkoutStore.serializer(),
                WorkoutStore(),
                onCorruption = { WorkoutStore.afterCorruption(now) },
            )
            assertEquals(1L, fresh.data.first().nextId)
        } finally {
            fs.deleteRecursively(dir)
        }
    }
}
