package com.phonelocksoft.applock.adapters

import android.util.Log
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import androidx.transition.TransitionManager
import com.bumptech.glide.Glide
import com.bumptech.glide.load.MultiTransformation
import com.bumptech.glide.request.RequestOptions
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.databinding.ItemIntruderBinding
import com.phonelocksoft.applock.model.Intruder
import com.phonelocksoft.applock.utils.ChangeBoundsTransition
import jp.wasabeef.glide.transformations.CropSquareTransformation
import jp.wasabeef.glide.transformations.RoundedCornersTransformation
import jp.wasabeef.glide.transformations.gpu.PixelationFilterTransformation
import java.text.SimpleDateFormat
import java.util.Locale

class IntruderAdapter(
    private val isPro: Boolean,
    private val onShowClick: (Intruder) -> Unit,
    private val onLongClick: () -> Unit,
    private val onSelect: () -> Unit,
    private val onCardClick: (Intruder) -> Unit
) : ListAdapter<Intruder, IntruderAdapter.ViewHolder>(IntruderDiffCallback) {
    private val TAG = "IntruderAdapter"

    class ViewHolder(val binding: ItemIntruderBinding) : RecyclerView.ViewHolder(binding.root) {
        var unlocked: Boolean = false
    }

    object IntruderDiffCallback : DiffUtil.ItemCallback<Intruder>() {
        override fun areItemsTheSame(oldItem: Intruder, newItem: Intruder): Boolean {
            return oldItem.uuid == newItem.uuid
        }

        override fun areContentsTheSame(oldItem: Intruder, newItem: Intruder): Boolean {
            return oldItem == newItem && oldItem.expanded == newItem.expanded && oldItem.selected == newItem.selected
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        return ViewHolder(
            ItemIntruderBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        )
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        Log.d(TAG, "onBindViewHolder: $position")
        holder.setIsRecyclable(false)

        val item = getItem(position)
        with(holder.binding) {
            TransitionManager.beginDelayedTransition(root, ChangeBoundsTransition())

            val density = root.context.resources.displayMetrics.density

            if (timeText.text.toString().isEmpty() || holder.unlocked != item.unlocked) {
                val multi = if (!item.unlocked) {
                    MultiTransformation(
                        CropSquareTransformation(),
                        PixelationFilterTransformation(),
                        RoundedCornersTransformation(
                            (10 * density).toInt(),
                            0,
                            RoundedCornersTransformation.CornerType.ALL
                        )
                    )
                } else {
                    MultiTransformation(
                        CropSquareTransformation(),
                        RoundedCornersTransformation(
                            (10 * density).toInt(),
                            0,
                            RoundedCornersTransformation.CornerType.ALL
                        )
                    )
                }
                Glide.with(image).load(item.image)
                    .apply(RequestOptions.bitmapTransform(multi))
                    .into(image)

                Glide.with(appIcon).load(item.appIcon).into(appIcon)
            }

            appName.text = item.appName

            val formatted =
                SimpleDateFormat(
                    "dd MMMM yyyy HH:mm:ss",
                    Locale.getDefault()
                ).format(item.timestamp)
            timeText.text = formatted

            countText.text = "${root.context.getString(R.string.attempts)} ${item.count}"
            openBtn.setOnClickListener {
                onShowClick(item)
            }
            card.setOnLongClickListener {
                onLongClick()
                true
            }
            card.setOnClickListener {
                if (item.expanded) {
                    item.selected = !item.selected
                    selectCircle.setImageResource(if (item.selected) R.drawable.ic_language_selected else R.drawable.ic_circle_border)
                    onSelect()
                } else {
                    onCardClick(item)
                }
            }

            if (item.expanded) {
                selectCircle.isVisible = true
                card.updateLayoutParams<ConstraintLayout.LayoutParams> {
                    marginStart = 0
                    marginEnd = (-10 * density).toInt()
                }
                selectCircle.setImageResource(if (item.selected) R.drawable.ic_language_selected else R.drawable.ic_circle_border)
                selectCircle.setOnClickListener {
                    item.selected = !item.selected
                    selectCircle.setImageResource(if (item.selected) R.drawable.ic_language_selected else R.drawable.ic_circle_border)
                    onSelect()
                }
                openBtn.isVisible = false
                adHint.isVisible = false
            } else {
                selectCircle.isVisible = false
                card.updateLayoutParams<ConstraintLayout.LayoutParams> {
                    marginStart = (20 * density).toInt()
                    marginEnd = (20 * density).toInt()
                }
                selectCircle.setOnClickListener(null)
                openBtn.isVisible = true
                adHint.isVisible = !item.unlocked && !isPro
            }

            holder.unlocked = item.unlocked
        }
    }
}