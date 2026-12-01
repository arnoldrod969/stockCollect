package com.jdcosmetics.stockcollect.data.prefs

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.jdcosmetics.stockcollect.ui.theme.OutilsCouleur
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt

/** Clair, sombre, ou celui du système (défaut). Stocké par son `name`. */
enum class ModeTheme { SYSTEME, CLAIR, SOMBRE }

/**
 * Apparence choisie par l'utilisateur.
 *
 * @property couleurSource couleur ARGB opaque d'où tout le schéma de couleurs est généré.
 * @property cheminLogo fichier du logo personnalisé dans `filesDir`, `null` pour le logo par défaut
 *   (l'icône de l'app). Le nom du fichier change à chaque import, ce qui suffit à invalider tout
 *   cache d'image indexé sur le chemin.
 */
data class Apparence(
    val mode: ModeTheme = ModeTheme.SYSTEME,
    val couleurSource: Int = OutilsCouleur.BLEU_JD,
    val cheminLogo: String? = null,
) {
    companion object {
        val PAR_DEFAUT = Apparence()
    }
}

/** Issue d'un import de logo. */
sealed class ResultatLogo {
    data class Importe(val chemin: String) : ResultatLogo()
    /** Le fichier choisi n'est pas une image que le système sait décoder. */
    object Illisible : ResultatLogo()
    data class Echec(val message: String) : ResultatLogo()
}

/**
 * Préférences d'apparence (TASK-24) : mode clair/sombre, couleur source, logo.
 *
 * En `SharedPreferences`, comme [ParametresSync] et pour les mêmes raisons : réglage d'appareil,
 * pas donnée de collecte — ni Room, ni migration. Exposées en [StateFlow] pour que le thème Compose
 * se recompose dès qu'un réglage change ; toute écriture passe par cette classe, qui republie
 * l'état elle-même (pas d'écouteur `OnSharedPreferenceChangeListener` à tenir).
 */
@Singleton
class PreferencesApparence @Inject constructor(@ApplicationContext context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(FICHIER, Context.MODE_PRIVATE)
    private val dossierLogo = File(appContext.filesDir, DOSSIER_LOGO)
    private val verrouLogo = Mutex()

    private val _etat = MutableStateFlow(lire())
    val etat: StateFlow<Apparence> = _etat.asStateFlow()

    /** Raccourci de lecture synchrone, pour le code hors Compose. */
    val apparence: Apparence get() = _etat.value

    fun definirMode(mode: ModeTheme) {
        prefs.edit().putString(CLE_MODE, mode.name).apply()
        _etat.value = _etat.value.copy(mode = mode)
    }

    /** L'alpha est forcé à 255 : une couleur source transparente n'a pas de sens. */
    fun definirCouleurSource(argb: Int) {
        val opaque = OutilsCouleur.opaque(argb)
        prefs.edit().putInt(CLE_COULEUR, opaque).apply()
        _etat.value = _etat.value.copy(couleurSource = opaque)
    }

    /**
     * Couleur saisie en hexadécimal (`#185FA5`, `185fa5`, `#18A`). Rien n'est modifié si la saisie
     * est invalide ; `false` permet alors à l'écran de le dire.
     */
    fun definirCouleurDepuisHex(saisie: String): Boolean {
        val couleur = OutilsCouleur.couleurDepuisHex(saisie) ?: return false
        definirCouleurSource(couleur)
        return true
    }

    /**
     * Copie l'image désignée par [uri] (sélecteur de fichiers, SAF) dans `filesDir`, réduite à
     * [RedimensionnementLogo.COTE_MAX] pixels de côté, en PNG (la transparence d'un logo est
     * conservée).
     *
     * Remplacement atomique : l'image est écrite sous un nom temporaire, renommée, **puis** le
     * réglage pointe dessus (`commit`, synchrone), **puis** l'ancien fichier est supprimé. À aucun
     * moment le réglage ne désigne un fichier absent ou à moitié écrit, même si l'app est tuée en
     * plein import ; au pire un fichier orphelin reste, nettoyé à l'import suivant.
     */
    suspend fun importerLogo(uri: Uri): ResultatLogo = withContext(Dispatchers.IO) {
        verrouLogo.withLock {
            try {
                val resolver = appContext.contentResolver
                val bornes = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                // inJustDecodeBounds : decodeStream rend TOUJOURS null, seules les bornes sont lues.
                // Le null à tester est celui du flux, pas celui du décodage (qui faisait échouer
                // tout import en « Fichier inaccessible »).
                val flux = resolver.openInputStream(uri)
                    ?: return@withLock ResultatLogo.Echec("Fichier inaccessible")
                flux.use { BitmapFactory.decodeStream(it, null, bornes) }
                if (bornes.outWidth <= 0 || bornes.outHeight <= 0) {
                    return@withLock ResultatLogo.Illisible
                }

                val options = BitmapFactory.Options().apply {
                    inSampleSize = RedimensionnementLogo.facteurEchantillonnage(
                        bornes.outWidth, bornes.outHeight
                    )
                }
                val decode = resolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, options)
                } ?: return@withLock ResultatLogo.Illisible

                val (largeur, hauteur) =
                    RedimensionnementLogo.dimensionsCibles(decode.width, decode.height)
                val image = if (largeur != decode.width || hauteur != decode.height) {
                    Bitmap.createScaledBitmap(decode, largeur, hauteur, true)
                        .also { if (it !== decode) decode.recycle() }
                } else {
                    decode
                }

                dossierLogo.mkdirs()
                val horodatage = System.currentTimeMillis()
                val temporaire = File(dossierLogo, "logo_$horodatage.tmp")
                val definitif = File(dossierLogo, "logo_$horodatage.png")
                try {
                    temporaire.outputStream().use { sortie ->
                        if (!image.compress(Bitmap.CompressFormat.PNG, 100, sortie)) {
                            throw IOException("Compression PNG refusée")
                        }
                        sortie.fd.sync()
                    }
                } finally {
                    image.recycle()
                }
                if (!temporaire.renameTo(definitif)) {
                    temporaire.delete()
                    return@withLock ResultatLogo.Echec("Impossible d'enregistrer le logo")
                }

                if (!prefs.edit().putString(CLE_LOGO, definitif.absolutePath).commit()) {
                    definitif.delete()
                    return@withLock ResultatLogo.Echec("Impossible d'enregistrer le réglage")
                }
                _etat.value = _etat.value.copy(cheminLogo = definitif.absolutePath)
                supprimerLogosSauf(definitif)
                ResultatLogo.Importe(definitif.absolutePath)
            } catch (e: SecurityException) {
                ResultatLogo.Echec("Accès au fichier refusé")
            } catch (e: IOException) {
                ResultatLogo.Echec(e.message ?: "Erreur de lecture ou d'écriture")
            } catch (e: OutOfMemoryError) {
                ResultatLogo.Echec("Image trop volumineuse")
            }
        }
    }

    /** Revient au logo par défaut (l'icône de l'app) et supprime le fichier importé. */
    suspend fun reinitialiserLogo() = withContext(Dispatchers.IO) {
        verrouLogo.withLock {
            // apply() suffit : si l'app meurt avant l'écriture, le réglage désigne un fichier
            // supprimé, et lire() retombe alors sur le logo par défaut.
            prefs.edit().remove(CLE_LOGO).apply()
            _etat.value = _etat.value.copy(cheminLogo = null)
            supprimerLogosSauf(null)
        }
    }

    /** Mode système, bleu JD, logo par défaut. */
    suspend fun reinitialiser() {
        reinitialiserLogo()
        prefs.edit().remove(CLE_MODE).remove(CLE_COULEUR).apply()
        _etat.value = Apparence.PAR_DEFAUT
    }

    private fun supprimerLogosSauf(aGarder: File?) {
        dossierLogo.listFiles()?.forEach { if (it != aGarder) it.delete() }
    }

    private fun lire(): Apparence {
        val mode = prefs.getString(CLE_MODE, null)
            ?.let { nom -> ModeTheme.entries.firstOrNull { it.name == nom } }
            ?: ModeTheme.SYSTEME
        val couleur = if (prefs.contains(CLE_COULEUR)) {
            OutilsCouleur.opaque(prefs.getInt(CLE_COULEUR, OutilsCouleur.BLEU_JD))
        } else {
            OutilsCouleur.BLEU_JD
        }
        // Un fichier disparu (données effacées à la main) retombe sur le logo par défaut plutôt
        // que de laisser une image vide à l'écran.
        val logo = prefs.getString(CLE_LOGO, null)?.takeIf { File(it).isFile }
        return Apparence(mode, couleur, logo)
    }

    private companion object {
        const val FICHIER = "preferences_apparence"
        const val CLE_MODE = "mode_theme"
        const val CLE_COULEUR = "couleur_source"
        const val CLE_LOGO = "chemin_logo"
        const val DOSSIER_LOGO = "apparence"
    }
}

/**
 * Calcul pur des dimensions du logo importé (testé en JVM, `RedimensionnementLogoTest`).
 *
 * Un logo s'affiche au plus sur quelques centaines de pixels ; garder la photo de 4000 px d'un
 * appareil coûterait de la mémoire à chaque affichage pour rien.
 */
object RedimensionnementLogo {

    /** Côté le plus long du logo enregistré, en pixels. */
    const val COTE_MAX = 512

    /**
     * Plus grande puissance de 2 qui garde l'image décodée **au moins** à [coteMax] sur son plus
     * grand côté (`inSampleSize` de `BitmapFactory`) : on sous-échantillonne au décodage pour la
     * mémoire, la mise à la taille exacte vient après ([dimensionsCibles]).
     */
    fun facteurEchantillonnage(largeur: Int, hauteur: Int, coteMax: Int = COTE_MAX): Int {
        val cote = max(largeur, hauteur)
        var facteur = 1
        while (cote / (facteur * 2) >= coteMax) facteur *= 2
        return facteur
    }

    /** Dimensions finales, proportions gardées, plus grand côté ≤ [coteMax], jamais agrandies. */
    fun dimensionsCibles(largeur: Int, hauteur: Int, coteMax: Int = COTE_MAX): Pair<Int, Int> {
        val cote = max(largeur, hauteur)
        if (cote <= coteMax) return largeur to hauteur
        val echelle = coteMax.toDouble() / cote
        return max(1, (largeur * echelle).roundToInt()) to max(1, (hauteur * echelle).roundToInt())
    }
}
