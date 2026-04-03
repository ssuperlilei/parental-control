package com.parentalcontrol.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.parentalcontrol.R

/** Data model for a single setup step page. */
data class SetupStep(
    val iconRes: Int,
    val title: String,
    val description: String,
    val grantLabel: String = "立即授权"
)

/**
 * ViewPager2 adapter that renders each [SetupStep] as a full-screen page.
 * Grant button clicks and granted-state changes are delegated to [onGrantClick].
 */
class SetupStepAdapter(
    private val steps: List<SetupStep>,
    private val onGrantClick: (position: Int) -> Unit
) : RecyclerView.Adapter<SetupStepAdapter.StepViewHolder>() {

    private val grantedStates = BooleanArray(steps.size) { false }

    fun setGranted(position: Int, granted: Boolean) {
        grantedStates[position] = granted
        notifyItemChanged(position)
    }

    fun isGranted(position: Int): Boolean = grantedStates[position]

    override fun getItemCount(): Int = steps.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): StepViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_setup_step, parent, false)
        return StepViewHolder(view)
    }

    override fun onBindViewHolder(holder: StepViewHolder, position: Int) {
        holder.bind(steps[position], grantedStates[position]) {
            onGrantClick(holder.bindingAdapterPosition)
        }
    }

    class StepViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val ivIcon: ImageView = itemView.findViewById(R.id.iv_icon)
        private val tvTitle: TextView = itemView.findViewById(R.id.tv_step_title)
        private val tvDesc: TextView = itemView.findViewById(R.id.tv_step_desc)
        private val btnGrant: Button = itemView.findViewById(R.id.btn_grant)
        private val llGranted: LinearLayout = itemView.findViewById(R.id.ll_granted)

        fun bind(step: SetupStep, granted: Boolean, onGrant: () -> Unit) {
            ivIcon.setImageResource(step.iconRes)
            tvTitle.text = step.title
            tvDesc.text = step.description
            btnGrant.text = step.grantLabel
            btnGrant.setOnClickListener { onGrant() }

            if (granted) {
                btnGrant.visibility = View.GONE
                llGranted.visibility = View.VISIBLE
            } else {
                btnGrant.visibility = View.VISIBLE
                llGranted.visibility = View.GONE
            }
        }
    }
}
