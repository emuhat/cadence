package com.theslarty.cadence.ui.runsession_editor

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.theslarty.cadence.R
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.id.CategoryID


class SongsourceEntryCategoryActivity : AppCompatActivity() {

    companion object {
        var EXCLUDE_MODE = "excludeMode"
        var SELECTED_CATEGORIES = "selectedCategories"
        var ENTRY_INDEX = "entryIndex"
    }

    private lateinit var _checkboxLayout: LinearLayout
    private var _catSet = mutableSetOf<CategoryID>()
    private var _excludeMode: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_songsource_entry_category_edit)

        _excludeMode = intent.getBooleanExtra(EXCLUDE_MODE, false)

        if (intent != null) {
            val integerList = intent.getIntegerArrayListExtra(SELECTED_CATEGORIES)
            if (integerList != null) {
                for (id in integerList) {
                    _catSet.add(CategoryID(id))
                }
            }
        }

        supportActionBar!!.title =
            if (_excludeMode) "Excluded Categories" else "Included Categories"
        _checkboxLayout = findViewById(R.id.info_categories_layout)

        makeCheckboxes()
    }

    override fun onDestroy() {
        super.onDestroy()
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(
            R.menu.songsource_entry_category_edit_menu, menu
        )
        return super.onCreateOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.save -> returnResults()
        }
        return super.onOptionsItemSelected(item)
    }

    private fun returnResults() {

        // Make sure we have some categories checked or this is pointless
        if (_catSet.isEmpty()) {
            Toast.makeText(this, "Need some categories!!", Toast.LENGTH_LONG).show()
            return
        }

        val resIntent = Intent()
        val integerList = ArrayList<Int>()
        for (catID in _catSet) {
            integerList.add(catID.value)
        }
        resIntent.putIntegerArrayListExtra(SELECTED_CATEGORIES, integerList)

        if (intent.hasExtra(ENTRY_INDEX)) {
            resIntent.putExtra(ENTRY_INDEX, intent.getIntExtra(ENTRY_INDEX, -1))
        }

        resIntent.putExtra(EXCLUDE_MODE, _excludeMode)

        setResult(RESULT_OK, resIntent)
        finish()
    }

    private fun makeCheckboxes() {
        val cats = DataManager.shared.db.getAllCategories()
        for (cat in cats) {
            val cb = CheckBox(this)
            cb.text = cat.name// + " " + cat.id.value.toString()
            _checkboxLayout.addView(cb)
            cb.isChecked = cat.id in _catSet

            var parameter = cb.getLayoutParams() as LinearLayout.LayoutParams
            parameter.setMargins(
                30, 30, parameter.rightMargin, 30
            )

            cb.setOnCheckedChangeListener { compoundButton, checked ->
                run {
                    if (checked) _catSet.add(cat.id)
                    else _catSet.remove(cat.id)
                }
            }

            cb.setLayoutParams(parameter)
        }
    }
}
