package com.geverna.data.backup

import android.net.Uri
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.geverna.data.database.ChatDatabaseV2
import com.geverna.data.database.entity.AgentToolBinding
import com.geverna.data.database.entity.ChatPlatformModelV2
import com.geverna.data.database.entity.ChatRoomV2
import com.geverna.data.database.entity.MessageV2
import com.geverna.data.database.entity.PlatformV2
import com.geverna.data.database.entity.ToolConnection
import com.geverna.data.model.ClientType
import com.geverna.data.security.SecretVault
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PortableBackupInstrumentedTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun database() = Room.inMemoryDatabaseBuilder(context, ChatDatabaseV2::class.java).build()

    private class MemoryVault(private val fail: Boolean = false) : SecretVault {
        val records = mutableMapOf<String, ByteArray>()
        override suspend fun put(secretRef: String, secret: ByteArray) {
            if (fail && records.isNotEmpty()) error("Simulated vault failure")
            records[secretRef] = secret.copyOf()
        }
        override suspend fun read(secretRef: String) = records[secretRef]?.copyOf()
        override suspend fun delete(secretRef: String) { records.remove(secretRef)?.fill(0) }
    }

    @Test fun portableRoundTripAndRefusal() = runBlocking {
        val source = database()
        val destination = database()
        val failed = database()
        val sourceVault = MemoryVault()
        val destinationVault = MemoryVault()
        val failedVault = MemoryVault(fail = true)
        val file = File.createTempFile("portable-test-", ".gevbackup", context.cacheDir)
        val uri = Uri.fromFile(file)
        val password = "synthetic-test-password".toCharArray()
        try {
            sourceVault.put("test_profile", "dummy-provider-key".encodeToByteArray())
            sourceVault.put("test_plugin", "dummy-plugin-key".encodeToByteArray())
            sourceVault.put("image_studio_cloudflare_account", "0123456789abcdef0123456789abcdef".encodeToByteArray())
            source.platformDao().addPlatform(PlatformV2(id = 7, uid = "profile-7", name = "Provider", compatibleType = ClientType.OPENAI,
                enabled = true, apiUrl = "https://example.invalid/v1", model = "test-model", temperature = .5f, secretRef = "test_profile"))
            source.toolConnectionDao().upsertConnection(ToolConnection(connectionUid = "plugin-7", name = "Plugin", alias = "test",
                type = "MCP", endpointUrl = "https://example.invalid/mcp", authType = "BEARER", secretRef = "test_plugin", oauthClientId = "test-id", allowCleartext = true))
            source.toolConnectionDao().insertBinding(AgentToolBinding("binding-7", "profile-7", "plugin-7", "search"))
            source.chatRoomDao().addChatRoom(ChatRoomV2(id = 9, title = "Test chat", enabledPlatform = listOf("profile-7")))
            source.messageDao().addMessages(MessageV2(id = 11, chatId = 9, content = "Private test message", platformType = null))
            source.chatPlatformModelDao().upsertAll(ChatPlatformModelV2(9, "profile-7", "chat-model"))
            PortableBackupStore(context, source, sourceVault).export(uri, password)
            assertFalse(file.readBytes().decodeToString().contains("dummy-provider-key"))
            val importer = PortableBackupStore(context, destination, destinationVault)
            assertTrue(runCatching { importer.restore(uri, "wrong-test-password".toCharArray()) }.isFailure)
            assertTrue(destination.platformDao().getPlatforms().isEmpty())
            assertTrue(destinationVault.records.isEmpty())
            importer.restore(uri, password)
            val profile = destination.platformDao().getPlatforms().single()
            assertEquals(7, profile.id)
            assertEquals("profile-7", profile.uid)
            assertEquals("test-model", profile.model)
            assertNull(profile.token)
            assertNotEquals("test_profile", profile.secretRef)
            assertEquals("dummy-provider-key", destinationVault.read(requireNotNull(profile.secretRef))?.decodeToString())
            val plugin = destination.toolConnectionDao().listConnections().single()
            assertEquals("test-id", plugin.oauthClientId)
            assertFalse(plugin.allowCleartext)
            assertEquals("dummy-plugin-key", destinationVault.read(requireNotNull(plugin.secretRef))?.decodeToString())
            assertEquals("search", destination.toolConnectionDao().listBindingsByProfile("profile-7").single().toolName)
            assertEquals("Test chat", destination.chatRoomDao().getChatRooms().single().title)
            assertEquals("Private test message", destination.messageDao().loadMessages(9).single().content)
            assertEquals("chat-model", destination.chatPlatformModelDao().getByChatId(9).single().model)
            assertEquals("0123456789abcdef0123456789abcdef", destinationVault.read("image_studio_cloudflare_account")?.decodeToString())
            assertTrue(runCatching { importer.restore(uri, password) }.isFailure)
            assertEquals(1, destination.platformDao().getPlatforms().size)
            assertTrue(runCatching { PortableBackupStore(context, failed, failedVault).restore(uri, password) }.isFailure)
            assertTrue(failed.platformDao().getPlatforms().isEmpty())
            assertTrue(failedVault.records.isEmpty())
        } finally {
            password.fill('\u0000'); file.delete(); source.close(); destination.close(); failed.close()
        }
        Unit
    }
}
