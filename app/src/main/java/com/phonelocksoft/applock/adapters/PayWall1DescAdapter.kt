package com.phonelocksoft.applock.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.databinding.ItemPaywallOneDescBinding

class PayWall1DescAdapter :
    RecyclerView.Adapter<PayWall1DescAdapter.ViewHolder>() {
    class ViewHolder(val binding: ItemPaywallOneDescBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        return ViewHolder(
            ItemPaywallOneDescBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        )
    }

    override fun getItemCount(): Int {
        return Int.MAX_VALUE
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val title = when (position % 5) {
            0 -> holder.binding.root.context.getString(R.string.no_advertising)
            1 -> holder.binding.root.context.getString(R.string.selfie_of_intruder)
            2 -> holder.binding.root.context.getString(R.string.failure_message)
            3 -> holder.binding.root.context.getString(R.string.random_keyboard)
            else -> holder.binding.root.context.getString(R.string.invisible_lines)
        }
        val desc = when (position % 5) {
            0 -> holder.binding.root.context.getString(R.string.no_ad_desc)
            1 -> holder.binding.root.context.getString(R.string.intruder_desc)
            2 -> holder.binding.root.context.getString(R.string.fake_error_purchase_desc)
            3 -> holder.binding.root.context.getString(R.string.shuffle_keyboard_desc)
            else -> holder.binding.root.context.getString(R.string.invisible_lines_purchase_desc)
        }
        with(holder.binding) {
            pagerTitle.text = title
            pagerDesc.text = desc
        }
    }
}