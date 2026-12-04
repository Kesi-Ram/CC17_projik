package com.example.cc17_projik

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.cc17_projik.databinding.ItemNotificationBinding

data class NotificationRow(
    val notification: AppNotification,
    val listing: Listing?
)

class NotificationAdapter(
    private val onClick: (AppNotification) -> Unit
) : ListAdapter<NotificationRow, NotificationAdapter.Holder>(object : DiffUtil.ItemCallback<NotificationRow>() {
    override fun areItemsTheSame(old: NotificationRow, new: NotificationRow) =
        old.notification.id == new.notification.id

    override fun areContentsTheSame(old: NotificationRow, new: NotificationRow) = old == new
}) {
    class Holder(val binding: ItemNotificationBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemNotificationBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val row = getItem(position)
        with(holder.binding) {
            tvTitle.text = row.notification.title
            tvMessage.text = row.notification.message
            val isCommunityEvent = row.notification.type == NotificationType.COMMUNITY_EVENT
            tvAvatar.text = if (isCommunityEvent) {
                "U"
            } else {
                row.notification.actorName.firstOrNull()?.uppercase() ?: "G"
            }
            tvAvatar.setBackgroundResource(
                if (isCommunityEvent) R.drawable.bg_notification_avatar_green
                else R.drawable.bg_notification_avatar_lilac
            )
            tvAvatar.setTextColor(
                if (isCommunityEvent) root.context.getColor(R.color.white)
                else android.graphics.Color.rgb(86, 58, 133)
            )
            imgProduct.isVisible = row.listing != null
            row.listing?.let { listing ->
                imgProduct.showItemPhoto(listing.imageUri, listing.imageRes)
            } ?: imgProduct.setImageDrawable(null)
            root.setOnClickListener { onClick(row.notification) }
        }
    }
}
