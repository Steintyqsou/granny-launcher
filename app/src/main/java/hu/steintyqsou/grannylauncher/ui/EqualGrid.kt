package hu.steintyqsou.grannylauncher.ui

import android.view.View
import android.widget.LinearLayout

/**
 * Gombrács PONTOSAN egyforma cellákkal.
 *
 * `GridLayout` helyett, mert az a súlyozott, 0 méretű cellákat a TARTALMUK
 * legkisebb méretére is méretezi, és csak a maradékot osztja szét: a „WXYZ"
 * feliratú gomb oszlopa szélesebb lett, mint az „1"-esé, és a tárcsázó
 * szétcsúszott. A `LinearLayout` 0dp + súly párosa a tartalomtól függetlenül
 * egyenlően oszt.
 *
 * Az utolsó sor hiányzó celláit üres hely tölti ki, hogy a gombok ott se
 * nyúljanak szét.
 */
fun LinearLayout.fillEqualGrid(cells: List<View>, columns: Int, marginPx: Int) {
    removeAllViews()
    orientation = LinearLayout.VERTICAL
    cells.chunked(columns).forEach { sorCellak ->
        val sor = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        addView(sor, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        repeat(columns) { i ->
            val cell = sorCellak.getOrNull(i) ?: View(context)
            sor.addView(
                cell,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                    setMargins(marginPx, marginPx, marginPx, marginPx)
                },
            )
        }
    }
}
