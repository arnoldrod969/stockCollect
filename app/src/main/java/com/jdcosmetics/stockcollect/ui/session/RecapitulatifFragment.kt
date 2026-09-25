package com.jdcosmetics.stockcollect.ui.session

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.databinding.FragmentRecapitulatifBinding
import com.jdcosmetics.stockcollect.domain.service.totalIndicatif
import com.jdcosmetics.stockcollect.util.DateUtils
import com.jdcosmetics.stockcollect.util.FormatUtils
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class RecapitulatifFragment : Fragment() {

    private var _binding: FragmentRecapitulatifBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SaisieViewModel by activityViewModels()
    private val args: RecapitulatifFragmentArgs by navArgs()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRecapitulatifBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupListeners()
        observeViewModel()
    }

    private fun setupListeners() {
        binding.btnConfirmerCloture.setOnClickListener {
            viewModel.cloturer()
        }

        binding.btnRetourSaisie.setOnClickListener {
            findNavController().navigateUp()
        }
    }

    private fun observeViewModel() {
        viewModel.sessionCourante.observe(viewLifecycleOwner) { session ->
            session ?: return@observe
            binding.tvTypeOperation.text = TypeOperation.label(session.typeOperation)
            binding.tvDateHeure.text = DateUtils.toDisplay(session.dateHeureDebut)
            val commande = session.typeOperation == TypeOperation.COMMANDE
            binding.blocCommande.isVisible = commande
            if (commande) {
                binding.tvNomClient.text = session.nomClient.orEmpty()
                binding.tvNumDocument.text = session.numDocument.orEmpty()
            }
            binding.tvNbLignesTotal.text = "${session.nbLignes} ligne${if (session.nbLignes > 1) "s" else ""}"
        }

        viewModel.lignes.observe(viewLifecycleOwner) { lignes ->
            val apercu = lignes.take(3)
            binding.tvApercuLignes.text = apercu.joinToString("\n") { ligne ->
                // Le prix unitaire n'apparaît que sur une ligne de pré-commande : un inventaire
                // garde exactement son aperçu d'avant.
                val prix = ligne.prixVenteSnap?.let { " × ${FormatUtils.formatPrix(it)}" }.orEmpty()
                "• ${ligne.nomProduitSnap}  →  ${FormatUtils.formatQuantite(ligne.quantite)}$prix"
            }
            val total = totalIndicatif(lignes)
            binding.tvTotalIndicatif.isVisible = total != null
            binding.tvTotalIndicatif.text =
                total?.let { "Total indicatif : ${FormatUtils.formatPrix(it)}" }
            val restant = lignes.size - apercu.size
            binding.tvPlusLignes.visibility = if (restant > 0) View.VISIBLE else View.GONE
            binding.tvPlusLignes.text =
                "+ $restant autre${if (restant > 1) "s" else ""} ligne${if (restant > 1) "s" else ""}"
        }

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is SaisieUiState.SessionCloturee -> {
                    findNavController().navigate(
                        RecapitulatifFragmentDirections.actionRecapitulatifToHome()
                    )
                    viewModel.resetState()
                }
                is SaisieUiState.Loading -> {
                    binding.btnConfirmerCloture.isEnabled = false
                }
                is SaisieUiState.Erreur -> {
                    binding.btnConfirmerCloture.isEnabled = true
                    // Une clôture refusée ne se voyait nulle part : l'écran restait identique et
                    // le magasinier retapait le bouton sans savoir que c'était déjà fait.
                    MaterialAlertDialogBuilder(requireContext())
                        .setTitle("La clôture n'a pas eu lieu")
                        .setMessage(state.message)
                        .setPositiveButton("Fermer", null)
                        .show()
                    viewModel.resetState()
                }
                else -> binding.btnConfirmerCloture.isEnabled = true
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
