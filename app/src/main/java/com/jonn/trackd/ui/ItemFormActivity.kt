package com.jonn.trackd.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.jonn.trackd.AppGraph
import com.jonn.trackd.R
import com.jonn.trackd.data.ItemAction
import com.jonn.trackd.data.MediaCategory
import com.jonn.trackd.data.MediaItem
import com.jonn.trackd.data.MediaStatus
import com.jonn.trackd.data.NewItemDraft
import com.jonn.trackd.data.OperationResult
import com.jonn.trackd.data.ProgressRules
import com.jonn.trackd.data.ProgressUnit
import com.jonn.trackd.graph

class ItemFormActivity : Activity() {
    private lateinit var appGraph: AppGraph

    private lateinit var formTitle: TextView
    private lateinit var inputTitle: EditText
    private lateinit var inputTotal: EditText
    private lateinit var inputCurrent: EditText
    private lateinit var inputStep: EditText
    private lateinit var labelTotal: TextView
    private lateinit var categoryContainer: LinearLayout
    private lateinit var unitContainer: LinearLayout
    private lateinit var coverPreview: ImageView
    private lateinit var btnPickCover: TextView
    private lateinit var btnRemoveCover: TextView
    private lateinit var newActiveContainer: LinearLayout
    private lateinit var checkActive: CheckBox
    private lateinit var checkActiveHint: TextView
    private lateinit var actionsContainer: LinearLayout
    private lateinit var btnActionStart: TextView
    private lateinit var actionRow: LinearLayout
    private lateinit var btnActionComplete: TextView
    private lateinit var btnActionBacklog: TextView
    private lateinit var btnActionReopen: TextView
    private lateinit var btnSave: TextView
    private lateinit var btnDelete: TextView
    private lateinit var btnBack: TextView

    private val categoryChips = LinkedHashMap<MediaCategory, TextView>()
    private val unitChips = LinkedHashMap<ProgressUnit, TextView>()

    private var itemId = 0L
    private var existing: MediaItem? = null
    private var category = MediaCategory.BOOKS
    private var unit = ProgressUnit.PAGES
    private var unitTouched = false

    private var pendingCoverUri: Uri? = null
    private var pendingCoverPreview: Bitmap? = null
    private var existingCoverFile: String? = null
    private var existingCoverBitmap: Bitmap? = null
    private var existingCoverLoadRequested = false
    private var removeCover = false
    private var placeholderLetter = '?'

    private var activeSlotsAvailable = true
    private var saving = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_item_form)
        Ui.edgeToEdge(this, findViewById(R.id.screen_root), includeIme = true)
        appGraph = applicationContext.graph
        itemId = intent.getLongExtra(EXTRA_ITEM_ID, 0L)

        bindViews()
        setupChips()
        setupListeners()

        if (itemId > 0L) {
            formTitle.setText(R.string.form_edit_title)
            btnSave.setText(R.string.save_edit)
            newActiveContainer.visibility = View.GONE
            actionsContainer.visibility = View.GONE
            btnSave.isEnabled = false
            btnSave.alpha = 0.55f
            appGraph.runAsync({ appGraph.repository.getSync(itemId) }) { item ->
                if (item == null) {
                    toast(getString(R.string.item_not_found))
                    finish()
                } else {
                    btnSave.isEnabled = true
                    btnSave.alpha = 1f
                    populateExisting(item)
                }
            }
        } else {
            formTitle.setText(R.string.form_new_title)
            btnSave.setText(R.string.save_new)
            newActiveContainer.visibility = View.VISIBLE
            actionsContainer.visibility = View.GONE
            inputCurrent.setText("0")
            checkActive.isChecked = true
            selectCategory(MediaCategory.BOOKS)
            applyActiveCheckboxState()
            appGraph.runAsync({ appGraph.repository.countActiveSync() }) { count ->
                activeSlotsAvailable = count < ProgressRules.MAX_ACTIVE
                applyActiveCheckboxState()
            }
        }
    }

    private fun bindViews() {
        formTitle = findViewById(R.id.form_title)
        inputTitle = findViewById(R.id.input_title)
        inputTotal = findViewById(R.id.input_total)
        inputCurrent = findViewById(R.id.input_current)
        inputStep = findViewById(R.id.input_step)
        labelTotal = findViewById(R.id.label_total)
        categoryContainer = findViewById(R.id.category_container)
        unitContainer = findViewById(R.id.unit_container)
        coverPreview = findViewById(R.id.cover_preview)
        btnPickCover = findViewById(R.id.btn_pick_cover)
        btnRemoveCover = findViewById(R.id.btn_remove_cover)
        newActiveContainer = findViewById(R.id.new_active_container)
        checkActive = findViewById(R.id.check_active)
        checkActiveHint = findViewById(R.id.check_active_hint)
        actionsContainer = findViewById(R.id.actions_container)
        btnActionStart = findViewById(R.id.btn_action_start)
        actionRow = findViewById(R.id.action_row)
        btnActionComplete = findViewById(R.id.btn_action_complete)
        btnActionBacklog = findViewById(R.id.btn_action_backlog)
        btnActionReopen = findViewById(R.id.btn_action_reopen)
        btnSave = findViewById(R.id.btn_save)
        btnDelete = findViewById(R.id.btn_delete)
        btnBack = findViewById(R.id.btn_back)
    }

    private fun setupChips() {
        for (cat in MediaCategory.entries) {
            val chip = createChip(getString(cat.labelRes))
            chip.setOnClickListener { selectCategory(cat) }
            categoryChips[cat] = chip
            categoryContainer.addView(chip)
        }
        for (progressUnit in ProgressUnit.entries) {
            val chip = createChip(getString(progressUnit.chipLabelRes))
            chip.setOnClickListener {
                unitTouched = true
                onUnitChosen(progressUnit)
            }
            unitChips[progressUnit] = chip
            unitContainer.addView(chip)
        }
    }

    private fun createChip(label: String): TextView = TextView(this).apply {
        text = label
        textSize = 14f
        gravity = Gravity.CENTER
        setPadding(dp(14f), dp(9f), dp(14f), dp(9f))
        isClickable = true
        isFocusable = true
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { marginEnd = dp(8f) }
    }

    private fun setupListeners() {
        btnBack.setOnClickListener { finish() }
        btnPickCover.setOnClickListener { pickCover() }
        btnRemoveCover.setOnClickListener { removeCurrentCover() }
        btnSave.setOnClickListener {
            val item = buildCurrentItem() ?: return@setOnClickListener
            persist(item, ItemAction.NONE)
        }
        btnActionStart.setOnClickListener {
            buildCurrentItem()?.let { persist(it, ItemAction.START) }
        }
        btnActionComplete.setOnClickListener {
            buildCurrentItem()?.let { persist(it, ItemAction.COMPLETE) }
        }
        btnActionBacklog.setOnClickListener {
            buildCurrentItem()?.let { persist(it, ItemAction.MOVE_TO_BACKLOG) }
        }
        btnActionReopen.setOnClickListener {
            buildCurrentItem()?.let { persist(it, ItemAction.REOPEN) }
        }
        btnDelete.setOnClickListener { confirmDelete() }

        inputTitle.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (pendingCoverPreview == null && (removeCover || existingCoverFile == null)) {
                    if (firstLetter(s?.toString()) != placeholderLetter) showPlaceholder()
                }
            }
        })
    }

    private fun selectCategory(newCategory: MediaCategory) {
        category = newCategory
        refreshCategoryChips()
        if (existing == null && !unitTouched) onUnitChosen(newCategory.defaultUnit)
        if (pendingCoverPreview == null && (removeCover || existingCoverFile == null)) showPlaceholder()
    }

    private fun onUnitChosen(newUnit: ProgressUnit) {
        val previous = unit
        unit = newUnit
        refreshUnitChips()

        val stepText = inputStep.text?.toString().orEmpty()
        if (stepText.isEmpty() || stepText == previous.defaultStep.toString()) {
            inputStep.setText(newUnit.defaultStep.toString())
        }

        if (newUnit == ProgressUnit.PERCENT) {
            inputTotal.setText("100")
            inputTotal.isEnabled = false
            inputTotal.alpha = 0.55f
        } else {
            inputTotal.isEnabled = true
            inputTotal.alpha = 1f
            if (previous == ProgressUnit.PERCENT) inputTotal.setText("")
        }
        updateTotalLabel()
    }

    private fun refreshCategoryChips() {
        categoryChips.forEach { (cat, chip) -> styleChip(chip, cat == category) }
    }

    private fun refreshUnitChips() {
        unitChips.forEach { (progressUnit, chip) -> styleChip(chip, progressUnit == unit) }
    }

    private fun styleChip(chip: TextView, selected: Boolean) {
        chip.isSelected = selected
        chip.setBackgroundResource(if (selected) R.drawable.bg_filter_selected else R.drawable.bg_filter_unselected)
        chip.setTextColor(getColor(if (selected) R.color.on_accent else R.color.text_secondary))
    }

    private fun updateTotalLabel() {
        labelTotal.text = getString(R.string.form_total_label, getString(unit.amountLabelRes))
    }

    private fun populateExisting(item: MediaItem) {
        existing = item
        category = item.category
        unit = item.unit
        unitTouched = true
        existingCoverFile = item.coverFileName

        formTitle.setText(R.string.form_edit_title)
        inputTitle.setText(item.title)
        inputTotal.setText(if (item.unit == ProgressUnit.PERCENT) "100" else item.total.toString())
        inputCurrent.setText(item.current.toString())
        inputStep.setText(item.step.toString())

        val percent = item.unit == ProgressUnit.PERCENT
        inputTotal.isEnabled = !percent
        inputTotal.alpha = if (percent) 0.55f else 1f

        refreshCategoryChips()
        refreshUnitChips()
        updateTotalLabel()
        setupActionButtons(item.status)
        actionsContainer.visibility = View.VISIBLE
        newActiveContainer.visibility = View.GONE
        updateCoverPreview()
    }

    private fun setupActionButtons(status: MediaStatus) {
        btnActionStart.visibility = if (status == MediaStatus.BACKLOG) View.VISIBLE else View.GONE
        actionRow.visibility = if (status == MediaStatus.ACTIVE) View.VISIBLE else View.GONE
        btnActionReopen.visibility = if (status == MediaStatus.COMPLETED) View.VISIBLE else View.GONE
    }

    private fun applyActiveCheckboxState() {
        if (existing != null) return
        if (activeSlotsAvailable) {
            checkActive.isEnabled = true
            checkActive.alpha = 1f
            checkActiveHint.setText(R.string.check_active_hint)
        } else {
            checkActive.isChecked = false
            checkActive.isEnabled = false
            checkActive.alpha = 0.6f
            checkActiveHint.setText(R.string.check_active_full)
        }
    }

    // ----- Cover handling -----

    private fun pickCover() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }
        @Suppress("DEPRECATION")
        startActivityForResult(intent, REQ_PICK_COVER)
    }

    @Deprecated("Activity result is handled by the platform fragment-less API on purpose")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_PICK_COVER || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        appGraph.runAsync({ appGraph.coverStore.previewFromUri(uri) }) { preview ->
            if (preview == null) {
                toast(getString(R.string.cover_load_error))
            } else {
                pendingCoverUri = uri
                pendingCoverPreview = preview
                removeCover = false
                updateCoverPreview()
            }
        }
    }

    private fun updateCoverPreview() {
        val pending = pendingCoverPreview
        if (pending != null) {
            coverPreview.setImageBitmap(pending)
            btnPickCover.setText(R.string.cover_change)
            btnRemoveCover.visibility = View.VISIBLE
            return
        }
        if (!removeCover && existingCoverFile != null) {
            val loaded = existingCoverBitmap
            if (loaded != null) {
                coverPreview.setImageBitmap(loaded)
                btnPickCover.setText(R.string.cover_change)
                btnRemoveCover.visibility = View.VISIBLE
            } else if (!existingCoverLoadRequested) {
                loadExistingCover()
            }
            return
        }
        showPlaceholder()
    }

    private fun loadExistingCover() {
        existingCoverLoadRequested = true
        val fileName = existingCoverFile ?: return
        appGraph.runAsync({ appGraph.coverStore.loadCover(fileName, PREVIEW_W, PREVIEW_H) }) { bitmap ->
            existingCoverBitmap = bitmap
            if (pendingCoverPreview == null && !removeCover && existingCoverFile == fileName) {
                if (bitmap != null) {
                    coverPreview.setImageBitmap(bitmap)
                    btnPickCover.setText(R.string.cover_change)
                    btnRemoveCover.visibility = View.VISIBLE
                } else {
                    showPlaceholder()
                }
            }
        }
    }

    private fun removeCurrentCover() {
        pendingCoverUri = null
        pendingCoverPreview = null
        existingCoverBitmap = null
        removeCover = true
        showPlaceholder()
    }

    private fun showPlaceholder() {
        placeholderLetter = firstLetter(inputTitle.text?.toString())
        coverPreview.setImageBitmap(
            appGraph.coverStore.placeholder(category, inputTitle.text?.toString().orEmpty(), PREVIEW_W, PREVIEW_H)
        )
        btnRemoveCover.visibility = View.GONE
        btnPickCover.setText(R.string.cover_pick)
    }

    private fun firstLetter(title: String?): Char =
        title?.trim()?.firstOrNull()?.uppercaseChar() ?: '?'

    // ----- Saving and actions -----

    private fun buildCurrentItem(): MediaItem? {
        val title = inputTitle.text.toString().trim()
        val percent = unit == ProgressUnit.PERCENT
        val total = if (percent) 100 else inputTotal.text.toString().trim().toIntOrNull() ?: -1
        val currentText = inputCurrent.text.toString().trim()
        val current = if (currentText.isEmpty()) 0 else currentText.toIntOrNull() ?: -1
        val step = inputStep.text.toString().trim().toIntOrNull() ?: -1

        val error = ProgressRules.validate(title, total, current, step)
        if (error != null) {
            toast(ItemText.validationMessage(this, error))
            return null
        }

        val base = existing
        return if (base == null) {
            MediaItem(
                title = title,
                category = category,
                unit = unit,
                total = total,
                current = current,
                step = step,
                status = MediaStatus.BACKLOG
            )
        } else {
            base.copy(
                title = title,
                category = category,
                unit = unit,
                total = total,
                current = current,
                step = step
            )
        }
    }

    private fun persist(item: MediaItem, action: ItemAction) {
        if (saving) return
        val isNew = existing == null
        val newCover = pendingCoverUri
        val remove = newCover == null && removeCover
        val draft = if (isNew) {
            NewItemDraft(
                title = item.title,
                category = item.category,
                unit = item.unit,
                total = item.total,
                current = item.current,
                step = item.step,
                addToActive = activeSlotsAvailable && checkActive.isChecked
            )
        } else {
            null
        }

        setSaving(true)
        appGraph.runAsync(
            work = {
                if (isNew) {
                    appGraph.repository.createSync(draft!!, newCover)
                } else {
                    appGraph.repository.saveSync(item, action, newCover, remove)
                }
            },
            onMain = { outcome ->
                when (outcome.result) {
                    OperationResult.OK -> {
                        if (outcome.coverFailed) toast(getString(R.string.cover_save_error))
                        setResult(RESULT_OK)
                        finish()
                    }
                    OperationResult.LIMIT_REACHED -> {
                        setSaving(false)
                        showLimitDialog()
                    }
                    OperationResult.NOT_FOUND -> {
                        setSaving(false)
                        toast(getString(R.string.item_not_found))
                        finish()
                    }
                    else -> {
                        setSaving(false)
                        toast(getString(R.string.save_error))
                    }
                }
            },
            onError = {
                setSaving(false)
                toast(getString(R.string.save_error))
            }
        )
    }

    private fun setSaving(value: Boolean) {
        saving = value
        val alpha = if (value) 0.55f else 1f
        listOf(
            btnSave, btnActionStart, btnActionComplete, btnActionBacklog, btnActionReopen,
            btnDelete, btnPickCover, btnRemoveCover, btnBack
        ).forEach {
            it.isEnabled = !value
            it.alpha = alpha
        }
    }

    private fun confirmDelete() {
        val base = existing ?: return
        AlertDialog.Builder(this)
            .setTitle(R.string.dialog_delete_title)
            .setMessage(R.string.dialog_delete_message)
            .setNegativeButton(R.string.dialog_cancel, null)
            .setPositiveButton(R.string.dialog_delete) { _, _ -> deleteExisting(base.id) }
            .show()
    }

    private fun deleteExisting(id: Long) {
        if (saving) return
        setSaving(true)
        appGraph.runAsync(
            work = { appGraph.repository.deleteSync(id) },
            onMain = {
                setResult(RESULT_OK)
                finish()
            },
            onError = {
                setSaving(false)
                toast(getString(R.string.save_error))
            }
        )
    }

    private fun showLimitDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.dialog_limit_title)
            .setMessage(R.string.dialog_limit_message)
            .setPositiveButton("OK", null)
            .show()
    }

    private fun dp(value: Float): Int = Ui.dp(this, value)

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val EXTRA_ITEM_ID = "item_id"
        const val EXTRA_QUICK_ADD = "quick_add"
        private const val REQ_PICK_COVER = 101
        private val PREVIEW_W = 288
        private val PREVIEW_H = 384

        fun intentForItem(context: android.content.Context, itemId: Long): Intent =
            Intent(context, ItemFormActivity::class.java).putExtra(EXTRA_ITEM_ID, itemId)

        fun intentForNew(context: android.content.Context): Intent =
            Intent(context, ItemFormActivity::class.java).putExtra(EXTRA_QUICK_ADD, true)
    }
}
