package com.jdcosmetics.stockcollect.ui.session

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jdcosmetics.stockcollect.data.db.entity.ArticleEntity
import com.jdcosmetics.stockcollect.databinding.ItemArticleRechercheBinding

/**
 * @param libelleStock stock Nirgescom à afficher sous l'article (TASK-20), `null` pour ne rien
 * afficher. En premier paramètre, avec une valeur par défaut, pour que les appels existants
 * `ArticleRechercheAdapter { article -> ... }` restent valables. Il doit être prêt **avant**
 * `submitList` : un changement de stock seul ne relance pas le bind.
 */
class ArticleRechercheAdapter(
    private val libelleStock: (ArticleEntity) -> String? = { null },
    private val onAjouter: (ArticleEntity) -> Unit
) : ListAdapter<ArticleEntity, ArticleRechercheAdapter.ViewHolder>(DiffCallback) {

    inner class ViewHolder(private val binding: ItemArticleRechercheBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(article: ArticleEntity) {
            binding.tvNomProduit.text = article.nomProduit
            binding.tvCodeProduit.text = article.codeProduit
            val stock = libelleStock(article)
            binding.tvStock.isVisible = stock != null
            binding.tvStock.text = stock
            binding.btnAjouter.setOnClickListener { onAjouter(article) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemArticleRechercheBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) =
        holder.bind(getItem(position))

    companion object DiffCallback : DiffUtil.ItemCallback<ArticleEntity>() {
        override fun areItemsTheSame(a: ArticleEntity, b: ArticleEntity) =
            a.codeProduit == b.codeProduit
        override fun areContentsTheSame(a: ArticleEntity, b: ArticleEntity) = a == b
    }
}
