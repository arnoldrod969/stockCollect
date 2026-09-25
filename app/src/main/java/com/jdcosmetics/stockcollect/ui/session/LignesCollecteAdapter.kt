package com.jdcosmetics.stockcollect.ui.session

import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.databinding.ItemLigneCollecteBinding
import com.jdcosmetics.stockcollect.util.FormatUtils

/**
 * La quantité à écrire pour le texte du champ, ou `null` s'il n'y a rien à écrire.
 *
 * Le champ affiche la quantité arrondie à une décimale : relire ce texte sans que l'utilisateur
 * l'ait touché réécrivait 1.25 en 1.3 au simple passage du focus. D'où [modifiee] : seul un champ
 * réellement édité depuis le bind est écrit. Comparer au texte affiché ne suffisait pas — retaper
 * exactement « 1.3 » pour corriger un 1.2999999999999998 (2.3 puis « − ») n'écrivait alors rien,
 * et la valeur restait non envoyable après une clôture irréversible.
 *
 * Fonction pure, hors du ViewHolder, pour être testée sans Android (LignesCollecteAdapterTest).
 */
internal fun quantiteAEcrire(saisie: String?, quantiteEnBase: Double, modifiee: Boolean): Double? {
    if (!modifiee) return null
    val q = saisie?.trim().orEmpty().toDoubleOrNull() ?: return null
    // Normalisée comme elle sera écrite : 1.2345 tapé sur une ligne à 1.235 ne change rien.
    return FormatUtils.normaliserQuantite(q).takeIf { it >= 0 && it != quantiteEnBase }
}

class LignesCollecteAdapter(
    private val onQuantiteChanged: (LigneCollecteEntity, Double) -> Unit,
    private val onSupprimer: (LigneCollecteEntity) -> Unit
) : ListAdapter<LigneCollecteEntity, LignesCollecteAdapter.ViewHolder>(DiffCallback) {

    /** Libellé de stock Nirgescom par code produit (TASK-20) ; vide tant qu'il n'est pas connu. */
    private var stock: Map<String, String> = emptyMap()

    /**
     * Met à jour le stock affiché **sans rebinder les lignes** : un bind complet refait setText
     * sur le champ quantité, et effacerait une quantité en cours de frappe. D'où la charge utile
     * [CHARGE_STOCK], qui ne touche que le libellé.
     */
    fun afficherStock(libelles: Map<String, String>) {
        if (libelles == stock) return
        stock = libelles
        notifyItemRangeChanged(0, itemCount, CHARGE_STOCK)
    }

    inner class ViewHolder(private val binding: ItemLigneCollecteBinding) :
        RecyclerView.ViewHolder(binding.root) {

        /** Le champ a été édité depuis le dernier bind ou la dernière écriture. */
        private var saisieModifiee = false

        init {
            // Branché une seule fois : dans bind(), les watchers s'empileraient à chaque recyclage.
            binding.etQuantite.doAfterTextChanged { saisieModifiee = true }
        }

        fun bind(ligne: LigneCollecteEntity) {
            binding.tvNomProduit.text = ligne.nomProduitSnap
            binding.tvCodeProduit.text = ligne.codeProduit

            // Prix rayon figé : seules les lignes de pré-commande en portent un. Une ligne
            // d'inventaire (prix null) s'affiche exactement comme avant.
            val prix = ligne.prixVenteSnap
            binding.tvPrixUnitaire.isVisible = prix != null
            // 0 : l'article n'avait pas de prix au catalogue. L'API l'accepte, mais le total
            // annoncé au client serait faux sans que rien ne le signale.
            binding.tvPrixUnitaire.text = prix?.let {
                if (it == 0.0) "Prix non renseigné au catalogue (0 FCFA)"
                else "${FormatUtils.formatPrix(it)} l'unité"
            }
            bindStock(ligne)

            // Détacher le listener AVANT d'écrire la valeur : s'il était encore branché sur la
            // ligne précédente, la perte de focus qui suit le recyclage lui ferait lire la
            // nouvelle quantité et l'écrire sur l'ancien article.
            binding.etQuantite.onFocusChangeListener = null
            binding.etQuantite.setText(FormatUtils.formatQuantite(ligne.quantite))
            saisieModifiee = false   // après setText, qui vient de déclencher le watcher

            binding.etQuantite.setOnFocusChangeListener { _, hasFocus ->
                if (!hasFocus) validerSaisie()
            }

            // La perte de focus ne suffit pas : un MaterialButton ne prend pas le focus en mode
            // tactile, donc taper « Clôturer » juste après avoir saisi une quantité la laissait
            // dans le champ sans jamais l'écrire. Constaté sur l'émulateur : 25 tapé, 1.0 en base.
            // La touche de validation du clavier donne une seconde issue, plus naturelle.
            binding.etQuantite.setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_NEXT) {
                    validerSaisie()
                }
                false   // false : on laisse le clavier se fermer comme d'habitude
            }

            binding.btnMoins.setOnClickListener {
                val courante = ligneCourante() ?: return@setOnClickListener
                onQuantiteChanged(courante, maxOf(0.0, courante.quantite - 1))
            }

            binding.btnPlus.setOnClickListener {
                val courante = ligneCourante() ?: return@setOnClickListener
                onQuantiteChanged(courante, courante.quantite + 1)
            }

            binding.btnSupprimer.setOnClickListener {
                val courante = ligneCourante() ?: return@setOnClickListener
                onSupprimer(courante)
            }
        }

        /** Stock Nirgescom à côté de la quantité comptée ; masqué tant qu'il n'est pas calculé. */
        fun bindStock(ligne: LigneCollecteEntity) {
            val libelle = stock[ligne.codeProduit]
            binding.tvStockNirgescom.isVisible = libelle != null
            binding.tvStockNirgescom.text = libelle
        }

        /** Écrit la quantité tapée, si elle est lisible et différente de celle déjà enregistrée. */
        private fun validerSaisie() {
            val courante = ligneCourante() ?: return
            val q = quantiteAEcrire(
                binding.etQuantite.text?.toString(), courante.quantite, saisieModifiee
            ) ?: return
            saisieModifiee = false
            onQuantiteChanged(courante, q)
        }

        /**
         * Relit la ligne par la position courante du ViewHolder plutôt que par la capture faite
         * au bind : entre les deux, la vue a pu être recyclée sur un autre article.
         *
         * `adapterPosition` et non `bindingAdapterPosition` : recyclerview résout en 1.1.0 ici,
         * où le second n'existe pas encore. Sans ConcatAdapter, les deux sont équivalents.
         */
        private fun ligneCourante(): LigneCollecteEntity? {
            val position = adapterPosition
            if (position == RecyclerView.NO_POSITION || position >= itemCount) return null
            return getItem(position)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemLigneCollecteBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int, payloads: List<Any>) {
        if (payloads.isNotEmpty() && payloads.all { it == CHARGE_STOCK }) {
            holder.bindStock(getItem(position))
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
    }

    companion object DiffCallback : DiffUtil.ItemCallback<LigneCollecteEntity>() {
        private const val CHARGE_STOCK = "stock"

        override fun areItemsTheSame(a: LigneCollecteEntity, b: LigneCollecteEntity) =
            a.idLigne == b.idLigne
        override fun areContentsTheSame(a: LigneCollecteEntity, b: LigneCollecteEntity) =
            a == b
    }
}
