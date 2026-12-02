package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.core.media.PlayerLayoutPolicy
import org.junit.Assert.*
import org.junit.Test

class PlayerLayoutPolicyTest {
    @Test fun portraitStartsAsPreview() {
        assertFalse(PlayerLayoutPolicy.expanded(false,false,390f,820f))
        assertTrue(PlayerLayoutPolicy.expanded(true,false,390f,820f))
    }
    @Test fun landscapeStartsExpandedEvenOnTallDisplays() {
        assertTrue(PlayerLayoutPolicy.expanded(false,true,900f,450f))
        assertTrue(PlayerLayoutPolicy.expanded(false,true,800f,500f))
        assertTrue(PlayerLayoutPolicy.expanded(false,false,800f,450f))
    }
    @Test fun shortWindowsAndReturnToPortrait() {
        assertTrue(PlayerLayoutPolicy.autoFullscreen(false,350f,380f))
        assertFalse(PlayerLayoutPolicy.autoFullscreen(false,390f,820f))
    }
}
