package com.jdcosmetics.stockcollect.ui.historique

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jdcosmetics.stockcollect.R
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.StatutSync
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.databinding.ItemSessionHistoriqueBinding
import com.jdcosmetics.stockcollect.domain.service.estExportable
import com.jdcosmetics.stockcollect.ui.afficherStatutSession
import com.jdcosmetics.stockcollect.util.DateUtils

/**
 * Client puis numéro d'une pré-commande, sur une ligne : c'est par le client qu'on la cherche des
 * yeux, par le numéro qu'on la retrouve en caisse. Partagé avec l'écran Détail.
 */
internal fun libelleCommande(session: SessionEntity): String = listOfNotNull(
    session.nomClient?.takeIf { it.isNotBlank() },
    session.numDocument?.takeIf { it.isNotBlank() }
).joinToString(" · ")

class HistoriqueAdapter(
    private val onItemClick: (SessionEntity) -> Unit = {},
    private val onExporterClick: (SessionEntity) -> Unit = {}
) : ListAdapter<SessionEntity, HistoriqueAdapter.ViewHolder>(DiffCallback) {

    inner class ViewHolder(private val binding: ItemSessionHistoriqueBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(session: SessionEntity) {
            binding.tvType.text = TypeOperation.label(session.typeOperation)
            val commande = session.typeOperation == TypeOperation.COMMANDE
            binding.tvCommande.isVisible = commande
            binding.tvCommande.text = if (commande) libelleCommande(session) else null
            binding.tvDate.text = DateUtils.toDisplay(session.dateHeureDebut)
            binding.tvNbLignes.text = "${session.nbLignes} ligne${if (session.nbLignes > 1) "s" else ""}"

            binding.tvStatut.afficherStatutSession(session.statut)

            val brouillon = session.statut == StatutSession.BROUILLON
            binding.tvStatutSync.isVisible = !brouillon
            if (!brouillon) {
                binding.tvStatutSync.text = StatutSync.label(session.statutSync)
                binding.tvStatutSync.setTextColor(
                    ContextCompat.getColor(
                        binding.root.context,
                        when (session.statutSync) {
                            StatutSync.SYNCHRONISEE -> R.color.green_secondary
                            StatutSync.ECHEC_SYNC -> R.color.red_on_container
                            else -> R.color.on_surface_variant
                        }
                    )
                )
            }

            // Même règle que le service : un brouillon n'offre jamais l'export, une session déjà
            // exportée si (fichier perdu à réécrire).
            binding.btnExporterLigne.isVisible = estExportable(session.statut)
            binding.btnExporterLigne.setOnClickListener { onExporterClick(session) }

            binding.root.setOnClickListener { onItemClick(session) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemSessionHistoriqueBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) =
        holder.bind(getItem(position))

    companion object DiffCallback : DiffUtil.ItemCallback<SessionEntity>() {
        override fun areItemsTheSame(a: SessionEntity, b: SessionEntity) =
            a.idSession == b.idSession
        override fun areContentsTheSame(a: SessionEntity, b: SessionEntity) = a == b
    }
}
