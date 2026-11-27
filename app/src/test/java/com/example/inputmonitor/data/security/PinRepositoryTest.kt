package com.example.inputmonitor.data.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PinRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class InMemoryVerifierStore : PinVerifierStore {
        var value: String? = null
        var failWrites = false
        override fun read(): String? = value
        override fun write(serializedVerifier: String) {
            if (failWrites) throw IllegalStateException("Disk full")
            value = serializedVerifier
        }
    }

    @Test
    fun initialMigrationPersistsSaltedVerifierAndAcceptsDefaultPin() {
        val store = InMemoryVerifierStore()
        val repo = Pbkdf2PinRepository(store = store, iterations = 1_000)

        assertTrue(repo.hasPin())
        val persisted = store.value
        assertNotNull(persisted)
        assertFalse(persisted!!.contains("123456"))
        assertTrue(persisted.startsWith("v1:1000:"))
        assertTrue(repo.verifyPin("123456"))
        assertFalse(repo.verifyPin("000000"))
    }

    @Test
    fun verifyPinRejectsInvalidLengthsAndNonDigits() {
        val repo = Pbkdf2PinRepository(store = InMemoryVerifierStore(), iterations = 1_000)
        assertFalse(repo.verifyPin(""))
        assertFalse(repo.verifyPin("12345"))
        assertFalse(repo.verifyPin("1234567"))
        assertFalse(repo.verifyPin("12345a"))
    }

    @Test
    fun changePinSucceedsWithValidCurrentAndMatchingNewPin() {
        val store = InMemoryVerifierStore()
        val repo = Pbkdf2PinRepository(store = store, iterations = 1_000)
        val originalVerifier = store.value

        val result = repo.changePin("123456", "654321", "654321")
        assertEquals(ChangePinResult.Success, result)
        assertNotEquals(originalVerifier, store.value)
        assertFalse(repo.verifyPin("123456"))
        assertTrue(repo.verifyPin("654321"))
    }

    @Test
    fun changePinRejectsIncorrectCurrentPin() {
        val repo = Pbkdf2PinRepository(store = InMemoryVerifierStore(), iterations = 1_000)
        val result = repo.changePin("111111", "654321", "654321")
        assertEquals(ChangePinResult.IncorrectCurrentPin, result)
        assertTrue(repo.verifyPin("123456"))
        assertFalse(repo.verifyPin("654321"))
    }

    @Test
    fun changePinRejectsMismatchedConfirmation() {
        val repo = Pbkdf2PinRepository(store = InMemoryVerifierStore(), iterations = 1_000)
        val result = repo.changePin("123456", "654321", "654322")
        assertEquals(ChangePinResult.PinMismatch, result)
        assertTrue(repo.verifyPin("123456"))
        assertFalse(repo.verifyPin("654321"))
    }

    @Test
    fun changePinRejectsInvalidPinLength() {
        val repo = Pbkdf2PinRepository(store = InMemoryVerifierStore(), iterations = 1_000)
        assertEquals(ChangePinResult.InvalidPinFormat, repo.changePin("123456", "12345", "12345"))
        assertEquals(ChangePinResult.InvalidPinFormat, repo.changePin("123456", "1234567", "1234567"))
        assertEquals(ChangePinResult.InvalidPinFormat, repo.changePin("123456", "12ab56", "12ab56"))
        assertTrue(repo.verifyPin("123456"))
    }

    @Test
    fun changePinRetainsExistingPinOnStorageFailure() {
        val store = InMemoryVerifierStore()
        val repo = Pbkdf2PinRepository(store = store, iterations = 1_000)
        assertTrue(repo.hasPin())

        store.failWrites = true
        val result = repo.changePin("123456", "654321", "654321")
        assertEquals(ChangePinResult.StorageError, result)
        assertTrue(repo.verifyPin("123456"))
        assertFalse(repo.verifyPin("654321"))
    }

    @Test
    fun changedPinPersistsAcrossRepositoryRecreation() {
        val verifierFile = File(tempFolder.root, "pin_verifier.dat")
        val firstRepo = Pbkdf2PinRepository(store = FilePinVerifierStore(verifierFile), iterations = 1_000)
        assertEquals(ChangePinResult.Success, firstRepo.changePin("123456", "246810", "246810"))

        val reloadedRepo = Pbkdf2PinRepository(store = FilePinVerifierStore(verifierFile), iterations = 1_000)
        assertFalse(reloadedRepo.verifyPin("123456"))
        assertTrue(reloadedRepo.verifyPin("246810"))
    }
}
