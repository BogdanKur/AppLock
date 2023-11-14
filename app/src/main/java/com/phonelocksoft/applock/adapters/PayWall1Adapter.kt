package com.phonelocksoft.applock.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.databinding.ItemPaywallOneBinding

class PayWall1Adapter : RecyclerView.Adapter<PayWall1Adapter.ViewHolder>() {
    class ViewHolder(val binding: ItemPaywallOneBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        return ViewHolder(
            ItemPaywallOneBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        )
    }

    override fun getItemCount(): Int = Int.MAX_VALUE

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val image = when (position % 5) {
            0 -> R.drawable.ic_paywall_no_ad
            1 -> R.drawable.ic_paywall_intruder
            2 -> R.drawable.ic_paywall_message
            3 -> R.drawable.ic_paywall_keyboard
            else -> R.drawable.ic_paywall_invisible_lines
        }
        holder.binding.image.setImageResource(image)
    }
}