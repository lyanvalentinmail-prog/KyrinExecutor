package com.nexus.executor.overlay

import org.junit.Assert.assertEquals
import org.junit.Test

class RobloxWindowClassifierTest {

    private val own = "com.nexus.executor"
    private val roblox = "com.roblox.client"

    @Test
    fun `roblox MainGameActivity means a match is running`() {
        val result = RobloxWindowClassifier.classify(
            packageName = roblox,
            className = "com.roblox.client.startup.MainGameActivity",
            ownPackage = own,
        )
        assertEquals(RobloxWindowState.MATCH, result)
    }

    @Test
    fun `roblox GameplayActivity variant also counts as match`() {
        val result = RobloxWindowClassifier.classify(
            packageName = roblox,
            className = "com.roblox.client.GameplayActivity",
            ownPackage = own,
        )
        assertEquals(RobloxWindowState.MATCH, result)
    }

    @Test
    fun `roblox splash is menu, not match`() {
        val result = RobloxWindowClassifier.classify(
            packageName = roblox,
            className = "com.roblox.client.startup.ActivitySplash",
            ownPackage = own,
        )
        assertEquals(RobloxWindowState.MENU, result)
    }

    @Test
    fun `roblox protocol launch is menu, not match`() {
        val result = RobloxWindowClassifier.classify(
            packageName = roblox,
            className = "com.roblox.client.ActivityProtocolLaunch",
            ownPackage = own,
        )
        assertEquals(RobloxWindowState.MENU, result)
    }

    @Test
    fun `roblox window with unknown class falls back to menu`() {
        val result = RobloxWindowClassifier.classify(
            packageName = roblox,
            className = null,
            ownPackage = own,
        )
        assertEquals(RobloxWindowState.MENU, result)
    }

    @Test
    fun `another app in front means outside`() {
        val result = RobloxWindowClassifier.classify(
            packageName = "com.whatsapp",
            className = "com.whatsapp.Main",
            ownPackage = own,
        )
        assertEquals(RobloxWindowState.OUTSIDE, result)
    }

    @Test
    fun `our own windows keep the previous decision`() {
        val result = RobloxWindowClassifier.classify(
            packageName = own,
            className = "com.nexus.executor.MainActivity",
            ownPackage = own,
        )
        assertEquals(RobloxWindowState.KEEP, result)
    }

    @Test
    fun `null package means outside`() {
        val result = RobloxWindowClassifier.classify(
            packageName = null,
            className = null,
            ownPackage = own,
        )
        assertEquals(RobloxWindowState.OUTSIDE, result)
    }

    @Test
    fun `match detection is case insensitive`() {
        val result = RobloxWindowClassifier.classify(
            packageName = roblox,
            className = "com.roblox.client.startup.maingameactivity",
            ownPackage = own,
        )
        assertEquals(RobloxWindowState.MATCH, result)
    }
}
