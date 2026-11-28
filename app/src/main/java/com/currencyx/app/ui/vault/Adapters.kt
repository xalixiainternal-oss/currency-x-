package com.currencyx.app.ui.vault

import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.currencyx.app.data.local.VaultItem
import com.currencyx.app.databinding.ItemMediaBinding
import com.currencyx.app.databinding.ItemRowBinding
import com.currencyx.app.domain.model.ItemType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.text.DateFormat
import java.util.Date

object VaultItemDiff : DiffUtil.ItemCallback<VaultItem>() {
    override fun areItemsTheSame(old: VaultItem, new: VaultItem) = old.id == new.id
    override fun areContentsTheSame(old: VaultItem, new: VaultItem) = old == new
}

/** Grid of decrypted-on-demand thumbnails. */
class MediaAdapter(
    private val scope: CoroutineScope,
    private val loadThumb: suspend (VaultItem) -> ByteArray?,
    private val onClick: (VaultItem) -> Unit,
    private val onLongClick: (VaultItem) -> Unit
) : ListAdapter<VaultItem, MediaAdapter.Holder>(VaultItemDiff) {

    class Holder(val b: ItemMediaBinding) : RecyclerView.ViewHolder(b.root) {
        var job: Job? = null
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemMediaBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        holder.job?.cancel()
        holder.b.thumb.setImageDrawable(null)
        holder.b.playBadge.isVisible = item.type == ItemType.VIDEO
        holder.b.root.setOnClickListener { onClick(item) }
        holder.b.root.setOnLongClickListener { onLongClick(item); true }
        holder.job = scope.launch {
            val bytes = loadThumb(item)
            if (bytes != null) {
                holder.b.thumb.load(ByteBuffer.wrap(bytes)) {
                    memoryCacheKey("thumb-${item.id}") // decoded bitmap reused when scrolling back
                    crossfade(150)
                }
            }
        }
    }

    override fun onViewRecycled(holder: Holder) {
        holder.job?.cancel()
        super.onViewRecycled(holder)
    }
}

/** Simple icon + name + meta rows, used by the Files and Notes tabs. */
class RowAdapter(
    @DrawableRes private val iconRes: Int,
    private val showSize: Boolean,
    private val onClick: (VaultItem) -> Unit,
    private val onLongClick: (VaultItem) -> Unit
) : ListAdapter<VaultItem, RowAdapter.Holder>(VaultItemDiff) {

    class Holder(val b: ItemRowBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemRowBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        val ctx = holder.b.root.context
        val date = DateFormat.getDateInstance().format(Date(item.createdAt))
        holder.b.icon.setImageResource(iconRes)
        holder.b.name.text = item.displayName
        holder.b.meta.text = if (showSize) "${Formatter.formatShortFileSize(ctx, item.sizeBytes)} · $date" else date
        holder.b.root.setOnClickListener { onClick(item) }
        holder.b.root.setOnLongClickListener { onLongClick(item); true }
    }
}
