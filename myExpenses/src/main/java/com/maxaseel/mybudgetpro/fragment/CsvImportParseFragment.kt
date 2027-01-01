package com.maxaseel.mybudgetpro.fragment

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.text.TextUtils
import android.text.format.Formatter
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.AccountEdit
import com.maxaseel.mybudgetpro.activity.Action
import com.maxaseel.mybudgetpro.activity.CsvImportActivity
import com.maxaseel.mybudgetpro.activity.ManageCategories
import com.maxaseel.mybudgetpro.activity.PickCategoryContract
import com.maxaseel.mybudgetpro.activity.ProtectedFragmentActivity
import com.maxaseel.mybudgetpro.adapter.CurrencyAdapter
import com.maxaseel.mybudgetpro.adapter.GroupedSpinnerAdapter
import com.maxaseel.mybudgetpro.adapter.IdAdapter
import com.maxaseel.mybudgetpro.adapter.SpinnerItem
import com.maxaseel.mybudgetpro.databinding.FilenameBinding
import com.maxaseel.mybudgetpro.databinding.ImportCsvParseBinding
import com.maxaseel.mybudgetpro.db2.Repository
import com.maxaseel.mybudgetpro.db2.getCategoryInfoList
import com.maxaseel.mybudgetpro.dialog.DialogUtils
import com.maxaseel.mybudgetpro.dialog.addAllAccountTypes
import com.maxaseel.mybudgetpro.dialog.configureCurrencySpinner
import com.maxaseel.mybudgetpro.dialog.configureDateFormat
import com.maxaseel.mybudgetpro.dialog.configureTypeSpinner
import com.maxaseel.mybudgetpro.dialog.getDisplayName
import com.maxaseel.mybudgetpro.export.qif.QifDateFormat
import com.maxaseel.mybudgetpro.io.ArabicStatementCsv
import com.maxaseel.mybudgetpro.io.BankStatementCsv
import com.maxaseel.mybudgetpro.io.CsvAmountFormat
import com.maxaseel.mybudgetpro.model.AccountType
import com.maxaseel.mybudgetpro.model.ContribFeature
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.provider.KEY_CURRENCY
import com.maxaseel.mybudgetpro.provider.filter.CategoryCriterion
import com.maxaseel.mybudgetpro.ui.SpinnerHelper
import com.maxaseel.mybudgetpro.util.CsvImportFile
import com.maxaseel.mybudgetpro.util.CsvImportFolder
import com.maxaseel.mybudgetpro.util.ImportFileResultHandler
import com.maxaseel.mybudgetpro.util.ImportFileResultHandler.FileNameHostFragment
import com.maxaseel.mybudgetpro.util.linkInputsWithLabels
import com.maxaseel.mybudgetpro.util.ui.checkNewAccountLimitation
import com.maxaseel.mybudgetpro.viewmodel.CurrencyViewModel
import com.maxaseel.mybudgetpro.viewmodel.ImportConfigurationViewModel
import com.maxaseel.mybudgetpro.viewmodel.data.AccountMinimal
import com.maxaseel.mybudgetpro.viewmodel.data.Currency
import com.maxaseel.mybudgetpro.viewmodel.data.Currency.Companion.create
import java.io.FileNotFoundException
import java.io.PushbackInputStream
import java.text.DateFormat
import java.util.Date
import org.json.JSONObject
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CsvImportParseFragment :
    Fragment(),
    View.OnClickListener,
    AdapterView.OnItemSelectedListener,
    FileNameHostFragment {

    private var _binding: ImportCsvParseBinding? = null
    private var _fileNameBinding: FilenameBinding? = null
    private val binding
        get() = _binding!!
    private val fileNameBinding
        get() = _fileNameBinding!!
    override var uri: Uri? = null
        set(value) {
            if (field != value) {
                csvType = null
                _binding?.csvAmountFormat?.setSelection(0)
            }
            field = value
            renderSetupStep()
        }
    private val currencyViewModel: CurrencyViewModel by viewModels()
    private val viewModel: ImportConfigurationViewModel by viewModels()
    private var pendingAccountId: Long?
        get() = viewModel.savedStateHandle["csv_pending_account"]
        set(value) {
            viewModel.savedStateHandle["csv_pending_account"] = value
        }


    @Inject
    lateinit var prefHandler: PrefHandler

    @Inject
    lateinit var repository: Repository

    override val prefKey: String = "import_csv_file_uri"

    override val filenameEditText: EditText
        get() = fileNameBinding.Filename

    @Suppress("UNCHECKED_CAST")
    private val accountsAdapter: IdAdapter<AccountMinimal>
        get() = binding.AccountTable.Account.adapter as IdAdapter<AccountMinimal>
    private val currencyAdapter: CurrencyAdapter
        get() = binding.AccountTable.Currency.adapter as CurrencyAdapter

    @Suppress("UNCHECKED_CAST")
    private val typeAdapter: GroupedSpinnerAdapter<Boolean, AccountType>
        get() = binding.AccountTable.AccountType.adapter
            as GroupedSpinnerAdapter<Boolean, AccountType>

    private lateinit var accountTypeSpinner: SpinnerHelper

    private var folderUri: Uri? = null
    private var folderFiles: List<CsvImportFile> = emptyList()
    private var folderLoad: Job? = null
    private var statementCategoryLoad: Job? = null
    private var sortByName = false
    private var headerCheck: Job? = null
    private var csvType: CsvType? = null
    private enum class CsvType(val label: Int) {
        Bank(R.string.csv_type_bank),
        Exported(R.string.csv_type_exported),
        Generic(R.string.csv_type_generic)
    }

    private val profileKey get() = csvType?.let { "csv_profile_${it.name}" }

    private fun renderSetupStep() {
        val current = _binding ?: return
        val type = csvType
        current.Table.isVisible = type != null
        current.csvFileStep.isVisible = type == null
        current.csvSetupContinue.setText(
            if (type == null) R.string.csv_analyze_file else R.string.csv_review_action
        )
        current.csvSetupContinue.isEnabled =
            uri != null && headerCheck?.isActive != true && (activity as? CsvImportActivity)?.idle == true &&
                (type == null || isReady)
        current.csvChooseFile.setText(if (uri == null) R.string.csv_choose_file else R.string.csv_change_file)
        if (type == null) return
        current.csvSourceType.text = getString(
            R.string.csv_source_summary,
            fileNameBinding.Filename.text,
            getString(type.label)
        )
        current.csvAmountFormat.isEnabled = type != CsvType.Bank
        current.csvStatementOptions.isVisible = type == CsvType.Bank
        current.csvManageCategories.isVisible = type != CsvType.Bank
        current.csvSettingsHint.setText(when {
            type == CsvType.Bank -> R.string.bank_statement_select_account
            getSelectedAccountId() == 0L &&
                (current.AccountTable.Currency.selectedItem as? Currency)?.code == "XXX" ->
                R.string.csv_no_currency_hint
            else -> R.string.csv_account_help
        })
        current.csvApplyProfile.isVisible = profileKey?.let { prefHandler.getString(it, null) } != null
        current.csvSaveProfile.isEnabled = isReady && getSelectedAccountId() > 0L
    }

    private fun advanceSetup() {
        val selected = uri ?: return
        if (headerCheck?.isActive == true || (activity as? CsvImportActivity)?.idle != true) return
        val encoding = binding.EncodingTable.Encoding.selectedItem as? String ?: return
        val previous = csvType
        val resolver = requireContext().contentResolver
        binding.csvSetupContinue.isEnabled = false
        headerCheck = viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    resolver.openInputStream(selected)?.use { stream ->
                        val input = PushbackInputStream(stream, ArabicStatementCsv.MAX_HEADER_BYTES)
                        when {
                            BankStatementCsv.detectAndRewind(input, encoding) != null -> CsvType.Bank
                            ArabicStatementCsv.detectAndRewind(input) -> CsvType.Exported
                            else -> CsvType.Generic
                        }
                    } ?: throw FileNotFoundException()
                }
            }
            headerCheck = null
            if (uri != selected || previous != csvType ||
                encoding != binding.EncodingTable.Encoding.selectedItem
            ) {
                renderSetupStep()
                return@launch
            }
            result.onSuccess { detected ->
                if (previous != detected) {
                    binding.csvAmountFormat.setSelection(if (detected == CsvType.Bank) 1 else 0)
                }
                csvType = detected
                renderSetupStep()
                if (previous == detected && isReady) {
                    parseSelectedFile()
                } else if (previous != detected) {
                    binding.csvSetupScroll.scrollTo(0, 0)
                }
            }.onFailure {
                renderSetupStep()
                (activity as? CsvImportActivity)?.showSnackBar(R.string.csv_cannot_read_file)
            }
        }
    }

    private fun saveProfile() {
        val key = profileKey ?: return
        if (!isReady || getSelectedAccountId() <= 0L) return
        val profile = JSONObject().apply {
            put("account", getSelectedAccountId())
            put("category", statementCategory)
            put("keepNotes", keepStatementNotes)
        }
        prefHandler.putString(key, profile.toString())
        renderSetupStep()
        (activity as? CsvImportActivity)?.showSnackBar(R.string.csv_profile_saved)
    }

    private fun applyProfile() {
        val stored = profileKey?.let { prefHandler.getString(it, null) } ?: return
        val profile = runCatching { JSONObject(stored) }.getOrNull() ?: return
        val account = profile.optLong("account")
        val position = accountsAdapter.getPosition(account)
        if (account <= 0L || position < 0 || accountsAdapter.getItem(position)?.id != account) {
            (activity as? CsvImportActivity)?.showSnackBar(R.string.csv_profile_account_unavailable)
            return
        }
        binding.AccountTable.Account.setSelection(position)
        binding.bankStatementCategory.setText(profile.optString("category"))
        binding.bankStatementKeepNotes.isChecked = profile.optBoolean("keepNotes")
    }

    fun onImportBusyChanged() = renderSetupStep()


    private val createImportAccount =
        registerForActivityResult(AccountEdit.Companion.CreateContract()) { result ->
            result?.takeIf { it > 0L }?.let { id ->
                pendingAccountId = id
                if (_binding != null) selectPendingAccount()
            }
        }

    private fun selectPendingAccount() {
        val id = pendingAccountId ?: return
        val position = accountsAdapter.getPosition(id)
        if (position >= 0) binding.AccountTable.Account.setSelection(position)
        renderSetupStep()
    }

    private val chooseStatementCategory =
        registerForActivityResult(PickCategoryContract(allowCreation = true)) { result ->
            val category = result as? CategoryCriterion
            if (category != null && _binding != null) {
                val categoryId = category.values.singleOrNull()?.takeIf { it > 0 }
                if (categoryId != null) {
                    statementCategoryLoad?.cancel()
                    binding.bankStatementCategory.setText("")
                    statementCategoryLoad = viewLifecycleOwner.lifecycleScope.launch {
                        val separator = prefHandler.requireString(
                            PrefKey.CSV_EXPORT_CATEGORY_SEPARATOR,
                            " > "
                        )
                        val path = withContext(Dispatchers.IO) {
                            runCatching {
                                statementCategoryPath(repository, categoryId, separator)
                            }.getOrNull()
                        }
                        if (_binding == null) return@launch
                        if (binding.bankStatementCategory.text.isNotEmpty()) return@launch
                        if (path == null) {
                            (requireActivity() as CsvImportActivity).showSnackBar(
                                R.string.bank_statement_category_unavailable
                            )
                        } else {
                            binding.bankStatementCategory.setText(path)
                        }
                    }
                } else if (category.values.isNotEmpty()) {
                    statementCategoryLoad?.cancel()
                    binding.bankStatementCategory.setText("")
                    (requireActivity() as CsvImportActivity).showSnackBar(
                        R.string.bank_statement_one_category
                    )
                }
            }
        }

    private val chooseFolder =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
            if (tree != null) {
                try {
                    requireContext().contentResolver.takePersistableUriPermission(
                        tree,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                    if (_binding != null) {
                        loadFolder(tree, remember = true)
                    } else {
                        CsvImportFolder.rememberFolder(requireContext(), tree)
                    }
                } catch (_: SecurityException) {
                    (requireActivity() as CsvImportActivity).showSnackBar(
                        R.string.csv_folder_permission_error
                    )
                } catch (_: IllegalArgumentException) {
                    (requireActivity() as CsvImportActivity).showSnackBar(
                        R.string.csv_folder_permission_error
                    )
                }
            }
        }

    private val chooseSingleFile =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { selected ->
            if (selected != null) {
                val persisted = try {
                    requireContext().contentResolver.takePersistableUriPermission(
                        selected,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                    true
                } catch (_: SecurityException) {
                    false
                } catch (_: IllegalArgumentException) {
                    false
                }
                if (!persisted) {
                    (requireActivity() as CsvImportActivity).showSnackBar(
                        R.string.csv_folder_permission_error
                    )
                }
                if (_binding != null) {
                    if (selectFile(selected) &&
                        persisted
                    ) {
                        CsvImportFolder.rememberFile(requireContext(), selected, false)
                    }
                    if (folderUri != null) showFolderFiles()
                } else if (persisted) {
                    CsvImportFolder.rememberFile(requireContext(), selected, false)
                }
            }
        }

    // Document providers can throw different exceptions; continue to propagate cancellation.
    @Suppress("TooGenericExceptionCaught")
    private fun loadFolder(tree: Uri, remember: Boolean = false) {
        folderLoad?.cancel()
        val context = requireContext().applicationContext
        val resolver = context.contentResolver
        folderLoad = viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    Result.success(CsvImportFolder.files(resolver, tree))
                } catch (error: Exception) {
                    if (error is CancellationException) throw error
                    Result.failure(error)
                }
            }
            if (_binding == null) return@launch
            result.onSuccess { files ->
                if (remember) {
                    if (CsvImportFolder.savedFolder(context) != tree) {
                        uri = null
                        fileNameBinding.Filename.setText("")
                        binding.csvSelectedFile.visibility = View.GONE
                    }
                    CsvImportFolder.rememberFolder(context, tree)
                }
                folderUri = tree
                folderFiles = files
                binding.browseCsvFolder.text = getString(
                    R.string.csv_selected_folder,
                    DocumentsContract.getTreeDocumentId(tree).substringAfter(':').trimEnd('/')
                        .substringAfterLast('/').ifBlank { getString(R.string.csv_storage_root) }
                )
                showFolderFiles()
                if (uri == null && CsvImportFolder.savedFileIsInFolder(context)) {
                    CsvImportFolder.savedFile(context)?.takeIf { saved ->
                        files.any {
                            it.uri ==
                                saved
                        }
                    }
                        ?.let { if (selectFile(it)) showFolderFiles() }
                }
            }.onFailure {
                binding.csvFolderFiles.removeAllViews()
                binding.csvFolderEmpty.visibility = View.GONE
                binding.csvFolderControls.visibility = View.GONE
                (requireActivity() as CsvImportActivity).showSnackBar(
                    R.string.csv_folder_unavailable
                )
            }
        }
    }

    // Keep construction and click handling for each folder row together.
    @Suppress("LongMethod")
    private fun showFolderFiles() {
        val context = requireContext()
        val query = binding.csvFileSearch.text.toString().trim()
        val ordered = CsvImportFolder.sorted(folderFiles, sortByName).filter {
            it.name.contains(query, ignoreCase = true)
        }
        binding.csvFileSearch.isVisible = folderFiles.isNotEmpty()
        binding.csvFolderEmpty.setText(
            if (query.isEmpty()) R.string.csv_folder_empty else R.string.csv_no_file_match
        )
        val dateFormat = DateFormat.getDateTimeInstance(
            DateFormat.MEDIUM,
            DateFormat.SHORT,
            resources.configuration.locales[0]
        )
        binding.csvFolderControls.visibility = View.VISIBLE
        binding.csvFileCount.text =
            resources.getQuantityString(R.plurals.csv_folder_file_count, ordered.size, ordered.size)
        binding.csvSortFiles.setText(
            if (sortByName) R.string.csv_sort_by_date else R.string.csv_sort_by_name
        )
        binding.csvFolderEmpty.visibility = if (ordered.isEmpty()) View.VISIBLE else View.GONE
        binding.csvFolderFiles.removeAllViews()
        val padding = (12 * resources.displayMetrics.density).toInt()
        ordered.forEach { file ->
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(padding, padding, padding, padding)
                minimumHeight = (64 * resources.displayMetrics.density).toInt()
                isFocusable = true
                isClickable = true
                val value = TypedValue()
                if (context.theme.resolveAttribute(
                        android.R.attr.selectableItemBackground,
                        value,
                        true
                    )
                ) {
                    setBackgroundResource(value.resourceId)
                }
            }
            val title = TextView(context).apply {
                text = if (uri == file.uri) "✓ ${file.name}" else file.name
                textSize = 16f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.MIDDLE
            }
            val size = Formatter.formatFileSize(context, file.size)
            val metadata = if (file.modified > 0L) {
                getString(R.string.csv_file_metadata, dateFormat.format(Date(file.modified)), size)
            } else {
                size
            }
            val detail = TextView(context).apply {
                text = metadata
                textSize = 12f
                alpha = .7f
            }
            row.addView(title)
            row.addView(detail)
            row.setOnClickListener {
                if (selectFile(file.uri)) {
                    CsvImportFolder.rememberFile(context, file.uri)
                    showFolderFiles()
                }
            }
            binding.csvFolderFiles.addView(row)
        }
    }

    // Keep existing provider failure handling at the file picker boundary.
    @Suppress("TooGenericExceptionCaught")
    private fun selectFile(selected: Uri?): Boolean = try {
        uri = selected
        ImportFileResultHandler.handleFilenameRequestResult(this, selected)
        binding.csvSelectedFile.text =
            getString(R.string.csv_selected_file, fileNameBinding.Filename.text)
        binding.csvSelectedFile.visibility = if (selected != null) View.VISIBLE else View.GONE
        selected != null
    } catch (error: Throwable) {
        uri = null
        binding.csvSelectedFile.visibility = View.GONE
        (requireActivity() as ProtectedFragmentActivity).showSnackBar(
            error.message ?: getString(R.string.csv_folder_unavailable)
        )
        false
    }

    private var currency: String? = null
    private var type: AccountType? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        if (savedInstanceState != null) {
            currency = savedInstanceState.getString(KEY_CURRENCY)
        }
        _binding = ImportCsvParseBinding.inflate(inflater, container, false)
        _fileNameBinding = FilenameBinding.bind(binding.root)
        binding.DateFormatTable.DateFormat.configureDateFormat(
            requireContext(),
            prefHandler,
            PREF_KEY_IMPORT_CSV_DATE_FORMAT
        )
        DialogUtils.configureEncoding(
            binding.EncodingTable.Encoding,
            activity,
            prefHandler,
            PREF_KEY_IMPORT_CSV_ENCODING
        )
        DialogUtils.configureDelimiter(
            binding.Delimiter,
            activity,
            prefHandler,
            PREF_KEY_IMPORT_CSV_DELIMITER
        )
        with(binding.AccountTable.Account) {
            adapter = IdAdapter<AccountMinimal>(requireContext())
            onItemSelectedListener = this@CsvImportParseFragment
        }
        binding.AccountTable.Currency.configureCurrencySpinner(this)

        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                currencyViewModel.currencies.collect { currencies: List<Currency?> ->
                    currencyAdapter.addAll(currencies.map {
                        if (it?.code == "XXX") it.copy(displayName = getString(R.string.csv_no_currency)) else it
                    })
                    binding.AccountTable.Currency.setSelection(
                        currencyAdapter.getPosition(
                            (binding.AccountTable.Account.selectedItem as? AccountMinimal)
                                ?.takeIf { it.id > 0L }?.let { create(it.currency, requireContext()) }
                                ?: currency?.let { create(it, requireContext()) } ?: currencyViewModel.default
                        )
                    )
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.accounts.collect {
                    accountsAdapter.clear()
                    accountsAdapter.addAll(it)
                    if (pendingAccountId != null) {
                        selectPendingAccount()
                    } else {
                        binding.AccountTable.Account.setSelection(
                            accountsAdapter.getPosition(viewModel.accountId)
                        )
                    }
                }
            }
        }

        with(binding.AccountTable.AccountType) {
            accountTypeSpinner = SpinnerHelper(this).also {
                it.setOnItemSelectedListener(this@CsvImportParseFragment)
            }
            val accountTypeAdapter = configureTypeSpinner()
            lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    viewModel.accountTypes.collect { accountTypes ->
                        accountTypeAdapter.addAllAccountTypes(accountTypes)
                        accountTypes.find { it.isCashAccount }?.let {
                            binding.AccountTable.AccountType.setSelection(
                                accountTypeAdapter.getPosition(
                                    it.id
                                )
                            )
                        }
                    }
                }
            }
        }

        sortByName = savedInstanceState?.getBoolean("csv_sort_by_name") ?: false
        binding.csvAdvancedOptions.visibility =
            if (savedInstanceState?.getBoolean("csv_advanced_open") == true) {
                View.VISIBLE
            } else {
                View.GONE
            }
        binding.csvImportHistory.setOnClickListener { (activity as? CsvImportActivity)?.showImportHistory() }
        binding.csvAdvancedToggle.setOnClickListener {
            binding.csvAdvancedOptions.visibility =
                if (binding.csvAdvancedOptions.visibility == View.VISIBLE) {
                    View.GONE
                } else {
                    View.VISIBLE
                }
        }
        binding.csvSortFiles.setOnClickListener {
            sortByName = !sortByName
            showFolderFiles()
        }
        binding.csvRefreshFiles.setOnClickListener { folderUri?.let { loadFolder(it) } }
        binding.csvChooseFile.setOnClickListener(this)
        binding.csvFileSearch.doAfterTextChanged { showFolderFiles() }
        binding.csvSetupContinue.setOnClickListener { advanceSetup() }
        binding.csvChangeFile.setOnClickListener { returnToFileSelection() }
        binding.csvApplyProfile.setOnClickListener { applyProfile() }
        binding.csvSaveProfile.setOnClickListener { saveProfile() }
        fileNameBinding.btnBrowse.setOnClickListener(this)
        binding.browseCsvFolder.setOnClickListener { chooseFolder.launch(folderUri) }
        binding.csvCreateAccount.setOnClickListener {
            val host = requireActivity() as CsvImportActivity
            host.licenceHandler.updateNewAccountEnabled()
            if (prefHandler.getBoolean(PrefKey.NEW_ACCOUNT_ENABLED, true)) {
                createImportAccount.launch(Unit)
            } else {
                host.showContribDialog(ContribFeature.ACCOUNTS_UNLIMITED)
            }
        }
        binding.csvManageCategories.setOnClickListener {
            startActivity(Intent(requireContext(), ManageCategories::class.java).apply {
                action = Action.MANAGE.name
            })
        }
        binding.bankStatementChooseCategory.setOnClickListener {
            chooseStatementCategory.launch(null to null)
        }
        binding.bankStatementCategory.doAfterTextChanged {
            binding.bankStatementClearCategory.isVisible = !it.isNullOrBlank()
        }
        binding.bankStatementClearCategory.setOnClickListener {
            statementCategoryLoad?.cancel()
            binding.bankStatementCategory.text.clear()
        }
        linkInputsWithLabels(binding.Table)
        linkInputsWithLabels(binding.csvAdvancedOptions)
        renderSetupStep()
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        ViewCompat.setOnApplyWindowInsetsListener(view, { v, insets ->
            val systemBarsAndCutouts = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )

            v.setPadding(
                systemBarsAndCutouts.left,
                systemBarsAndCutouts.top,
                systemBarsAndCutouts.right,
                systemBarsAndCutouts.bottom
            )

            WindowInsetsCompat.CONSUMED
        })
    }

    override fun onDestroyView() {
        super.onDestroyView()
        folderLoad?.cancel()
        folderLoad = null
        headerCheck?.cancel()
        headerCheck = null
        _binding = null
        _fileNameBinding = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        with((requireActivity().application as MyApplication).appComponent) {
            inject(this@CsvImportParseFragment)
            inject(currencyViewModel)
            inject(viewModel)
        }
    }

    override fun onResume() {
        super.onResume()
        val context = requireContext()
        if (uri == null && !CsvImportFolder.savedFileIsInFolder(context)) {
            CsvImportFolder.savedFile(context)?.let { selectFile(it) }
        }
        if (CsvImportFolder.savedFile(context) == null) {
            ImportFileResultHandler.handleFileNameHostOnResume(this, prefHandler)
        }
        if (uri != null && binding.csvSelectedFile.visibility != View.VISIBLE) {
            binding.csvSelectedFile.text =
                getString(R.string.csv_selected_file, fileNameBinding.Filename.text)
            binding.csvSelectedFile.visibility = View.VISIBLE
        }
        CsvImportFolder.savedFolder(context)?.let { loadFolder(it) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (uri != null) {
            outState.putString(prefKey, uri.toString())
        }
        outState.putString(KEY_CURRENCY, currency)
        outState.putString("csv_detected_type", csvType?.name)
        outState.putBoolean("csv_sort_by_name", sortByName)
        outState.putBoolean(
            "csv_advanced_open",
            _binding?.csvAdvancedOptions?.visibility == View.VISIBLE
        )
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)
        savedInstanceState?.getString(prefKey)?.toUri()?.let {
            runCatching {
                requireActivity().contentResolver.getDisplayName(it)
            }.onSuccess { displayName ->
                uri = it
                csvType = savedInstanceState.getString("csv_detected_type")
                    ?.let { name -> CsvType.entries.find { type -> type.name == name } }
                fileNameBinding.Filename.setText(displayName)
                renderSetupStep()
                binding.csvSelectedFile.text = getString(R.string.csv_selected_file, displayName)
                binding.csvSelectedFile.visibility = View.VISIBLE
            }
        }
    }

    override fun onClick(v: View) {
        try {
            chooseSingleFile.launch(arrayOf("*/*"))
        } catch (_: ActivityNotFoundException) {
            (requireActivity() as CsvImportActivity).showSnackBar(R.string.no_filemanager_installed)
        }
    }

    override fun checkTypeParts(mimeType: String, extension: String): Boolean {
        if (extension.equals("csv", ignoreCase = true)) return true
        val typeParts = mimeType.split('/')
        if (typeParts.isEmpty()) return false
        return typeParts[0].equals("text", ignoreCase = true) ||
            (typeParts.getOrNull(1)?.contains("csv", ignoreCase = true) == true)
    }

    override val typeName = "CSV"

    private fun parseSelectedFile() {
        val selected = uri?.takeIf { isReady } ?: return
        val format = binding.DateFormatTable.DateFormat.selectedItem as QifDateFormat
        val encoding = binding.EncodingTable.Encoding.selectedItem as String
        val delimiter =
            resources.getStringArray(
                R.array.pref_csv_import_delimiter_values
            )[binding.Delimiter.selectedItemPosition]
        with(prefHandler) {
            putString(PREF_KEY_IMPORT_CSV_DELIMITER, delimiter)
            putString(PREF_KEY_IMPORT_CSV_ENCODING, encoding)
            putString(PREF_KEY_IMPORT_CSV_DATE_FORMAT, format.name)
        }
        ImportFileResultHandler.maybePersistUri(this, prefHandler)
        (activity as? CsvImportActivity)?.parseFile(selected, delimiter[0], encoding)
    }

    fun returnToFileSelection(): Boolean {
        val current = _binding ?: return false
        if (csvType == null) return false
        headerCheck?.cancel()
        headerCheck = null
        csvType = null
        renderSetupStep()
        current.csvSetupScroll.scrollTo(0, 0)
        return true
    }

    val isReady: Boolean
        get() {
            val currentBinding = _binding ?: return false
            val id = currentBinding.AccountTable.Account.selectedItemId
            return uri != null && csvType != null && pendingAccountId == null &&
                id != AdapterView.INVALID_ROW_ID &&
                currentBinding.AccountTable.Currency.selectedItem is Currency &&
                currentBinding.AccountTable.AccountType.selectedItem is SpinnerItem.Item<*> &&
                (id != 0L || (csvType != CsvType.Bank &&
                    prefHandler.getBoolean(PrefKey.NEW_ACCOUNT_ENABLED, true)))
        }

    override fun onItemSelected(
        parent: AdapterView<*>,
        view: View?,
        position: Int,
        id: Long
    ) {
        when (parent.id) {
            R.id.Currency -> {
                if (viewModel.accountId == 0L) {
                    currency = (parent.selectedItem as? Currency)?.code
                }
                renderSetupStep()
                return
            }

            R.id.AccountType -> {
                if (viewModel.accountId == 0L) {
                    type = (parent.selectedItem as? SpinnerItem.Item<AccountType>)?.data
                }
                renderSetupStep()
                return
            }

            else -> {
                val selected = accountsAdapter.getItem(position) ?: return
                viewModel.accountId = selected.id
                if (pendingAccountId == selected.id) pendingAccountId = null

                binding.AccountTable.Account.checkNewAccountLimitation(
                    prefHandler,
                    requireContext()
                )
                with(binding.AccountTable.Currency) {
                    setSelection(
                        currencyAdapter.getPosition(
                            create(
                                if (selected.id == 0L &&
                                    currency != null
                                ) {
                                    currency!!
                                } else {
                                    selected.currency
                                },
                                requireActivity()
                            )
                        )
                    )
                    isEnabled = position == 0
                }
                with(binding.AccountTable.AccountType) {
                    if (selected.id != 0L && selected.type != null) {
                        setSelection(typeAdapter.getPosition(selected.type.id))
                    }
                    isEnabled = position == 0
                }
                renderSetupStep()
            }
        }
    }

    override fun onNothingSelected(parent: AdapterView<*>?) {}

    fun getSelectedAccountId(): Long = binding.AccountTable.Account.selectedItemId

    val selectedAccountLabel: String
        get() = (binding.AccountTable.Account.selectedItem as? AccountMinimal)?.label.orEmpty()

    val statementCategory: String
        get() = binding.bankStatementCategory.text.toString()

    val keepStatementNotes: Boolean
        get() = binding.bankStatementKeepNotes.isChecked

    fun getSelectedCurrency(): String = (binding.AccountTable.Currency.selectedItem as Currency)
        .code

    val dateFormat: QifDateFormat
        get() = binding.DateFormatTable.DateFormat.selectedItem as QifDateFormat

    @Suppress("UNCHECKED_CAST")
    val accountType: AccountType
        get() = (binding.AccountTable.AccountType.selectedItem as SpinnerItem.Item<AccountType>)
            .data

    val autoFillCategories: Boolean
        get() = binding.AutoFillTable.autofillCategories.isChecked

    val amountFormat: CsvAmountFormat
        get() = if (csvType == CsvType.Bank) {
            CsvAmountFormat.DOT_GROUPING
        } else when (binding.csvAmountFormat.selectedItemPosition) {
            1 -> CsvAmountFormat.DOT_GROUPING
            2 -> CsvAmountFormat.DOT_DECIMAL
            3 -> CsvAmountFormat.CURRENCY_DISPLAY
            else -> CsvAmountFormat.AUTOMATIC
        }

    val ignoreExistingTransactions: Boolean
        get() = binding.ignoreExistingTransactions.isChecked

    fun previewSettings(): ArrayList<String>? {
        if (!isReady) return null
        return arrayListOf(
            uri.toString(), getSelectedAccountId().toString(), getSelectedCurrency(), accountType.name,
            statementCategory, selectedAccountLabel, keepStatementNotes.toString(),
            binding.EncodingTable.Encoding.selectedItem.toString(),
            binding.Delimiter.selectedItemPosition.toString(),
            dateFormat.name, autoFillCategories.toString(), ignoreExistingTransactions.toString(),
            amountFormat.name,
            if (amountFormat == CsvAmountFormat.CURRENCY_DISPLAY) {
                prefHandler.getString(PrefKey.AMOUNT_DISPLAY).orEmpty()
            } else ""
        )
    }

    companion object {
        const val PREF_KEY_IMPORT_CSV_DATE_FORMAT = "import_csv_date_format"
        const val PREF_KEY_IMPORT_CSV_ENCODING = "import_csv_encoding"
        const val PREF_KEY_IMPORT_CSV_DELIMITER = "import_csv_delimiter"
        fun newInstance(): CsvImportParseFragment = CsvImportParseFragment()
    }
}

// A multi-select result may contain only a leaf label, so resolve the selected id.
// Reject names that the CSV category parser would split or unescape incorrectly.
internal fun statementCategoryPath(repository: Repository, id: Long, separator: String): String? {
    val labels = repository.getCategoryInfoList(id)?.map { it.label }.orEmpty()
    val ambiguousPath = separator.isEmpty() && labels.size > 1
    fun invalidLabel(label: String): Boolean {
        val hasSeparator = separator.isNotEmpty() && separator in label
        return label.isBlank() || '\\' in label || hasSeparator
    }
    if (labels.isEmpty() || ambiguousPath || labels.any(::invalidLabel)) {
        return null
    }
    return labels.joinToString(separator)
}
