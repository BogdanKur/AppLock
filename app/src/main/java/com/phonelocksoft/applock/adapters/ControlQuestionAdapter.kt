package com.phonelocksoft.applock.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.databinding.ItemControlQuestionBinding

class ControlQuestionAdapter(
    private val questions: List<String>,
    private val current: String,
    private val onClick: (String) -> Unit
) : RecyclerView.Adapter<ControlQuestionAdapter.ViewHolder>() {
    class ViewHolder(val binding: ItemControlQuestionBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        return ViewHolder(
            ItemControlQuestionBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        )
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val question = questions[position]
        with(holder.binding) {
            root.setBackgroundColor(
                if (question == current) ContextCompat.getColor(
                    root.context,
                    R.color.question_select_bg
                ) else ContextCompat.getColor(root.context, R.color.question_regular_bg)
            )
            text.text = question
            root.setOnClickListener {
                onClick(question)
            }
        }
    }

    override fun getItemCount(): Int = questions.size
}