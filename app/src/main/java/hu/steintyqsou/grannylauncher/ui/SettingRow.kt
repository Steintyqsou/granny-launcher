package hu.steintyqsou.grannylauncher.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.databinding.ItemSettingBinding

/** Egy beállítássor: kapcsoló (BE/KI pille), továbbvivő (›), vagy sima gomb. */
sealed class SettingRow {
    abstract val title: String
    abstract val subtitle: String

    data class Toggle(
        override val title: String,
        override val subtitle: String,
        val on: Boolean,
        val onToggle: () -> Unit,
    ) : SettingRow()

    data class Navigate(
        override val title: String,
        override val subtitle: String,
        val onClick: () -> Unit,
    ) : SettingRow()

    data class Action(
        override val title: String,
        override val subtitle: String = "",
        val danger: Boolean = false,
        val onClick: () -> Unit,
    ) : SettingRow()
}

fun ViewGroup.bindSettings(rows: List<SettingRow>, mode: PressMode) {
    removeAllViews()
    val inflater = LayoutInflater.from(context)

    for (row in rows) {
        val binding = ItemSettingBinding.inflate(inflater, this, false)
        binding.settingTitle.text = row.title
        binding.settingSubtitle.text = row.subtitle
        binding.settingSubtitle.visibility =
            if (row.subtitle.isEmpty()) View.GONE else View.VISIBLE

        when (row) {
            is SettingRow.Toggle -> {
                binding.settingPill.visibility = View.VISIBLE
                binding.settingPill.setText(if (row.on) R.string.settings_on else R.string.settings_off)
                binding.settingPill.setBackgroundResource(
                    if (row.on) R.drawable.bg_pill_on else R.drawable.bg_pill_off
                )
                binding.settingPill.setTextColor(
                    context.getColor(if (row.on) R.color.tab_on_text else R.color.text_muted)
                )
                binding.root.onPress(mode) { row.onToggle() }
            }
            is SettingRow.Navigate -> {
                binding.settingPill.visibility = View.GONE
                binding.settingChevron.visibility = View.VISIBLE
                binding.root.onPress(mode) { row.onClick() }
            }
            is SettingRow.Action -> {
                binding.settingPill.visibility = View.GONE
                if (row.danger) {
                    binding.root.setBackgroundResource(R.drawable.bg_danger)
                    binding.settingTitle.setTextColor(context.getColor(R.color.sos_soft))
                } else {
                    binding.settingTitle.setTextColor(context.getColor(R.color.text_soft))
                }
                binding.root.onPress(mode) { row.onClick() }
            }
        }
        addView(binding.root)
    }
}
