package com.jdcosmetics.stockcollect.ui.stock

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jdcosmetics.stockcollect.R
import com.jdcosmetics.stockcollect.data.db.dao.ArticleStock
import com.jdcosmetics.stockcollect.databinding.ItemArticleStockBinding
import com.jdcosmetics.stockcollect.domain.service.StockNirgescom

/**
 * Un article du catalogue et son stock Nirgescom. Un article sans ligne de stock affiche
 * « inconnu », jamais 0 : zéro est une information (l'article a bien sa ligne, à zéro).
 * Une quantité négative s'affiche telle quelle, en rouge : Nirgescom l'accepte, la tablette ne
 * corrige rien.
 */
class ArticleStockAdapter : ListAdapter<ArticleStock, ArticleStockAdapter.ViewHolder>(DiffCallback) {

    class ViewHolder(private val binding: ItemArticleStockBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(article: ArticleStock) {
            val contexte = binding.root.context
            binding.tvNomProduit.text = article.nomProduit
            binding.tvCodeProduit.text = article.codeProduit
            val quantite = article.quantite
            if (quantite == null) {
                binding.tvQuantiteStock.text = "inconnu"
                binding.tvQuantiteStock.setTextColor(
                    ContextCompat.getColor(contexte, R.color.on_surface_variant)
                )
            } else {
                binding.tvQuantiteStock.text = StockNirgescom.formatQuantite(quantite)
                binding.tvQuantiteStock.setTextColor(
                    ContextCompat.getColor(
                        contexte, if (quantite < 0) R.color.red_on_container else R.color.on_surface
                    )
                )
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemArticleStockBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    companion object DiffCallback : DiffUtil.ItemCallback<ArticleStock>() {
        override fun areItemsTheSame(a: ArticleStock, b: ArticleStock) = a.codeProduit == b.codeProduit
        override fun areContentsTheSame(a: ArticleStock, b: ArticleStock) = a == b
    }
}
