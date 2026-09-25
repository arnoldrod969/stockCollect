package com.jdcosmetics.stockcollect.ui.session

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.jdcosmetics.stockcollect.R
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.databinding.FragmentNouvelleSessionBinding
import com.jdcosmetics.stockcollect.domain.service.ValidationEnvoi
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class NouvelleSessionFragment : Fragment() {

    private var _binding: FragmentNouvelleSessionBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SaisieViewModel by activityViewModels()
    /** Inventaire ou pré-commande : les deux seuls types que l'API Nirgescom accepte. */
    private var typeSelectionne = TypeOperation.INVENTAIRE

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentNouvelleSessionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        savedInstanceState?.getString(ETAT_TYPE)?.let { typeSelectionne = it }
        afficherType()
        afficherDepot()
        setupListeners()
        observeViewModel()
    }

    /**
     * Rappel de ce qui sera inscrit dans la session. Une tablette non configurée reste utilisable —
     * la collecte et l'export CSV n'ont pas besoin du réseau — mais l'écran doit le dire, sans quoi
     * la session partirait sans dépôt sans que personne ne l'ait vu.
     */
    private fun afficherDepot() {
        val magasin = viewModel.magasinConfigure
        binding.tvDepot.text = magasin.ifBlank {
            "Aucun dépôt réglé. La session ne pourra pas être envoyée à Nirgescom, seulement " +
                "exportée en CSV. Réglez le dépôt dans Paramètres."
        }
        binding.tvDepot.setTextColor(
            ContextCompat.getColor(
                requireContext(),
                if (magasin.isBlank()) R.color.red_on_container else R.color.on_surface
            )
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(ETAT_TYPE, typeSelectionne)
    }

    /** La carte choisie porte la coche et un liseré épais ; le client n'est demandé qu'en pré-commande. */
    private fun afficherType() {
        val commande = typeSelectionne == TypeOperation.COMMANDE
        listOf(binding.cardInventaire to !commande, binding.cardCommande to commande)
            .forEach { (carte, choisie) ->
                carte.isChecked = choisie
                carte.strokeWidth = resources.getDimensionPixelSize(
                    if (choisie) R.dimen.liseret_carte_choisie else R.dimen.liseret_carte
                )
                carte.setStrokeColor(
                    ContextCompat.getColorStateList(
                        requireContext(), if (choisie) R.color.blue_primary else R.color.border
                    )
                )
            }
        binding.tilNomClient.isVisible = commande
        if (!commande) binding.tilNomClient.error = null
    }

    private fun setupListeners() {
        binding.cardInventaire.setOnClickListener {
            typeSelectionne = TypeOperation.INVENTAIRE
            afficherType()
        }
        binding.cardCommande.setOnClickListener {
            typeSelectionne = TypeOperation.COMMANDE
            afficherType()
            binding.etNomClient.requestFocus()
        }
        // L'erreur s'efface dès que le client est retapé : restée affichée, elle ferait croire le
        // nouveau nom refusé lui aussi.
        binding.etNomClient.doAfterTextChanged { binding.tilNomClient.error = null }

        binding.btnCommencerSaisie.setOnClickListener {
            val observations = binding.etObservations.text?.toString()?.trim()?.takeIf { it.isNotBlank() }
            if (typeSelectionne == TypeOperation.COMMANDE) {
                val client = binding.etNomClient.text?.toString()?.trim().orEmpty()
                // Refus sur le champ lui-même, avant tout appel : le ViewModel refait le contrôle,
                // mais son erreur passerait par un dialogue, loin du champ à corriger.
                val probleme = ValidationEnvoi.problemeNomClient(client)
                if (probleme != null) {
                    binding.tilNomClient.error = probleme
                    binding.etNomClient.requestFocus()
                    return@setOnClickListener
                }
                viewModel.creerSession(TypeOperation.COMMANDE, observations, client)
            } else {
                viewModel.creerSession(TypeOperation.INVENTAIRE, observations)
            }
        }
    }

    private fun observeViewModel() {
        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is SaisieUiState.SessionCreee -> {
                    val action = NouvelleSessionFragmentDirections
                        .actionNouvelleSessionToSaisie(state.idSession)
                    findNavController().navigate(action)
                    viewModel.resetState()
                }
                is SaisieUiState.BrouillonAutreType -> {
                    binding.btnCommencerSaisie.isEnabled = true
                    demanderQuoiFaireDuBrouillon(state)
                }
                is SaisieUiState.BrouillonCommandeEnCours -> {
                    binding.btnCommencerSaisie.isEnabled = true
                    demanderQuoiFaireDeLaCommande(state)
                }
                is SaisieUiState.Erreur -> {
                    binding.btnCommencerSaisie.isEnabled = true
                    // Sans cet affichage, un échec de création ne se voyait qu'au bouton qui
                    // redevenait cliquable : l'écran ne bougeait pas et rien n'était dit.
                    afficherErreur(state.message)
                    viewModel.resetState()
                }
                is SaisieUiState.Loading -> {
                    binding.btnCommencerSaisie.isEnabled = false
                }
                else -> binding.btnCommencerSaisie.isEnabled = true
            }
        }
    }

    /**
     * Un brouillon d'un autre type est en cours. Le reprendre en silence ferait collecter sous un
     * type que l'utilisateur n'a pas choisi ; la clôture irréversible rend l'erreur coûteuse.
     */
    private fun demanderQuoiFaireDuBrouillon(state: SaisieUiState.BrouillonAutreType) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Une collecte est déjà en cours")
            .setMessage(
                "Un brouillon « ${TypeOperation.label(state.typeBrouillon)} » n'est pas terminé, " +
                    "alors que vous démarrez « ${TypeOperation.label(state.typeDemande)} ».\n\n" +
                    "Une seule collecte peut être ouverte à la fois."
            )
            .setPositiveButton("Reprendre le brouillon") { _, _ ->
                viewModel.reprendreBrouillon(state.idSession)
            }
            .setNegativeButton("Ne rien faire") { _, _ -> viewModel.resetState() }
            // Retour ou tap hors du dialogue : sans ce reset, l'état restait BrouillonAutreType
            // dans le ViewModel partagé, et le dialogue ressurgissait à la prochaine ouverture
            // de l'écran, avant tout clic.
            .setOnCancelListener { viewModel.resetState() }
            .show()
    }

    /**
     * Une pré-commande n'est pas terminée. Elle appartient à son client : la reprendre en silence
     * mêlerait les articles de deux clients sous un seul numéro. On propose de la reprendre pour
     * la terminer, pas d'en ouvrir une seconde — une seule collecte ouverte à la fois.
     */
    private fun demanderQuoiFaireDeLaCommande(state: SaisieUiState.BrouillonCommandeEnCours) {
        val client = state.nomClient?.takeIf { it.isNotBlank() }?.let { " pour « $it »" }.orEmpty()
        val numero = state.numDocument?.let { " (n° $it)" }.orEmpty()
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Une pré-commande est déjà en cours")
            .setMessage(
                "La pré-commande$client$numero n'est pas terminée.\n\n" +
                    "Reprenez-la et clôturez-la avant d'en commencer une autre : une seule " +
                    "collecte peut être ouverte à la fois."
            )
            .setPositiveButton("Reprendre cette pré-commande") { _, _ ->
                viewModel.reprendreBrouillon(state.idSession)
            }
            .setNegativeButton("Ne rien faire") { _, _ -> viewModel.resetState() }
            .setOnCancelListener { viewModel.resetState() }
            .show()
    }

    private fun afficherErreur(message: String) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("La session n'a pas démarré")
            .setMessage(message)
            .setPositiveButton("Fermer", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val ETAT_TYPE = "type_selectionne"
    }
}
