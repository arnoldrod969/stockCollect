package com.jdcosmetics.stockcollect.data.prefs

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Import du logo depuis une image choisie. Le premier contrôle (« le fichier s'ouvre-t-il ? »)
 * testait le résultat d'un décodage `inJustDecodeBounds`, toujours `null` : tout import échouait
 * en « Fichier inaccessible ».
 */
@RunWith(AndroidJUnit4::class)
class ImportLogoTest {

    private val contexte = InstrumentationRegistry.getInstrumentation().targetContext
    private val preferences = PreferencesApparence(contexte)
    private val fichiers = mutableListOf<File>()

    @After
    fun nettoyer() = runBlocking {
        preferences.reinitialiserLogo()
        fichiers.forEach { it.delete() }
    }

    private fun image(nom: String, largeur: Int, hauteur: Int): Uri {
        val bitmap = Bitmap.createBitmap(largeur, hauteur, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val fichier = File(contexte.cacheDir, nom).also { fichiers += it }
        fichier.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        return Uri.fromFile(fichier)
    }

    @Test
    fun une_image_lisible_est_importee() = runBlocking {
        val resultat = preferences.importerLogo(image("logo_test.png", 300, 200))

        assertTrue("$resultat", resultat is ResultatLogo.Importe)
        val chemin = (resultat as ResultatLogo.Importe).chemin
        assertTrue(File(chemin).exists())
        assertEquals(chemin, preferences.etat.value.cheminLogo)
    }

    @Test
    fun un_fichier_qui_n_est_pas_une_image_est_illisible() = runBlocking {
        val fichier = File(contexte.cacheDir, "pas_une_image.png").also { fichiers += it }
        fichier.writeText("ceci n'est pas une image")

        assertEquals(ResultatLogo.Illisible, preferences.importerLogo(Uri.fromFile(fichier)))
    }

    @Test
    fun un_fichier_absent_echoue_sans_planter() = runBlocking {
        val resultat = preferences.importerLogo(Uri.fromFile(File(contexte.cacheDir, "absent.png")))

        assertTrue("$resultat", resultat is ResultatLogo.Echec)
    }
}
