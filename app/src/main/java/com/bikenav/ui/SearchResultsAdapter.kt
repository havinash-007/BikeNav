package com.bikenav.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bikenav.core.Destination
import com.bikenav.databinding.ItemSearchResultBinding

class SearchResultsAdapter(
    private val onSelected: (Destination) -> Unit,
) : ListAdapter<Destination, SearchResultsAdapter.ViewHolder>(Diff) {
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder = ViewHolder(
        ItemSearchResultBinding.inflate(LayoutInflater.from(parent.context), parent, false),
    )

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    inner class ViewHolder(private val binding: ItemSearchResultBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(destination: Destination) {
            binding.resultName.text = destination.name
            binding.resultAddress.text = destination.address.ifEmpty { "Saved destination" }
            binding.resultAddress.visibility = if (destination.address.isEmpty()) android.view.View.GONE else android.view.View.VISIBLE
            binding.root.setOnClickListener { onSelected(destination) }
            binding.root.isFocusable = true
            binding.root.isClickable = true
        }
    }

    private object Diff : DiffUtil.ItemCallback<Destination>() {
        override fun areItemsTheSame(oldItem: Destination, newItem: Destination) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Destination, newItem: Destination) = oldItem == newItem
    }
}
