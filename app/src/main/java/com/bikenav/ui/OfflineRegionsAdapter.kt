package com.bikenav.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bikenav.core.OfflineRegionInfo
import com.bikenav.databinding.ItemOfflineRegionBinding

class OfflineRegionsAdapter(
    private val onCancel: (String) -> Unit,
    private val onDelete: (String) -> Unit,
) : ListAdapter<OfflineRegionInfo, OfflineRegionsAdapter.ViewHolder>(Diff) {
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder = ViewHolder(
        ItemOfflineRegionBinding.inflate(LayoutInflater.from(parent.context), parent, false),
    )

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    inner class ViewHolder(private val binding: ItemOfflineRegionBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(region: OfflineRegionInfo) {
            binding.regionName.text = region.name
            binding.regionStatus.text = when {
                region.complete -> "Ready offline"
                region.downloading -> "${region.progress}%  ${region.message}"
                else -> region.message.ifEmpty { "Not downloaded" }
            }
            binding.regionProgress.progress = region.progress
            binding.regionProgress.isVisible = region.downloading
            binding.cancelRegion.isVisible = region.downloading
            binding.deleteRegion.isVisible = !region.downloading && region.id != "validation"
            binding.cancelRegion.setOnClickListener { onCancel(region.id) }
            binding.deleteRegion.setOnClickListener { onDelete(region.id) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<OfflineRegionInfo>() {
        override fun areItemsTheSame(oldItem: OfflineRegionInfo, newItem: OfflineRegionInfo) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: OfflineRegionInfo, newItem: OfflineRegionInfo) = oldItem == newItem
    }
}
