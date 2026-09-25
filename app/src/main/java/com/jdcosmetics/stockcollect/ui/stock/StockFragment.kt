package com.jdcosmetics.stockcollect.ui.stock

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.jdcosmetics.stockcollect.databinding.FragmentStockBinding
import dagger.hilt.android.AndroidEntryPoint

/**
 * Écran Stock (TASK-20) : consulter hors ligne le stock Nirgescom du dépôt réglé et le mettre à
 * jour quand la tablette est à portée du WiFi.
 */
@AndroidEntryPoint
class StockFragment : Fragment() {

    private var _binding: FragmentStockBinding? = null
    private val binding get() = _binding!!
    private val viewModel: StockViewModel by viewModels()
    private val adapter = ArticleStockAdapter()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentStockBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.rvStock.layoutManager = LinearLayoutManager(requireContext())
        binding.rvStock.addItemDecoration(
            DividerItemDecoration(requireContext(), DividerItemDecoration.VERTICAL)
        )
        binding.rvStock.adapter = adapter

        binding.btnMettreAJourStock.setOnClickListener { viewModel.mettreAJour() }
        binding.etFiltreStock.doAfterTextChanged { viewModel.filtrer(it?.toString().orEmpty()) }

        observeViewModel()
    }

    private fun observeViewModel() {
        viewModel.configure.observe(viewLifecycleOwner) { configure ->
            binding.btnMettreAJourStock.isVisible = configure
            binding.tvStockNonConfigure.isVisible = !configure
            binding.tvMagasinStock.text =
                if (configure) "Dépôt : ${viewModel.magasin}" else "Aucun dépôt réglé"
        }
        viewModel.descriptionCopie.observe(viewLifecycleOwner) { description ->
            binding.tvAgeStock.text = description
        }
        viewModel.articles.observe(viewLifecycleOwner) { articles ->
            adapter.submitList(articles)
            binding.tvStockVide.isVisible = articles.isEmpty()
            binding.tvStockVide.text =
                if (binding.etFiltreStock.text.isNullOrBlank()) "Aucun article au catalogue — importez-le d'abord"
                else "Aucun article ne correspond"
        }
        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            val enCours = state is StockUiState.Loading
            binding.progressStock.isVisible = enCours
            binding.btnMettreAJourStock.isEnabled = !enCours
            when (state) {
                is StockUiState.Succes -> {
                    Snackbar.make(binding.root, state.message, Snackbar.LENGTH_LONG).show()
                    viewModel.resetState()
                }
                is StockUiState.Echec -> {
                    // Dialogue, pas Snackbar : le message dit qui doit agir, il doit pouvoir se lire.
                    MaterialAlertDialogBuilder(requireContext())
                        .setTitle(state.titre)
                        .setMessage(state.message)
                        .setPositiveButton("OK", null)
                        .show()
                    viewModel.resetState()
                }
                else -> {}
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Le dépôt réglé a pu changer dans Paramètres : la copie vaut-elle encore ?
        viewModel.rafraichir()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.rvStock.adapter = null
        _binding = null
    }
}
