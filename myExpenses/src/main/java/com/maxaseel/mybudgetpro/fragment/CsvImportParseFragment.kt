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
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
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
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.CsvImportActivity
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
import com.maxaseel.mybudgetpro.model.AccountType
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
import java.text.DateFormat
import java.util.Date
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
            field = value
            requireActivity().invalidateOptionsMenu()
        }
    private val currencyViewModel: CurrencyViewModel by viewModels()
    private val viewModel: ImportConfigurationViewModel by viewModels()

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

    private val chooseStatementCategory =
        registerForActivityResult(PickCategoryContract()) { result ->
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
                    DocumentsContract.getTreeDocumentId(tree)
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
        val ordered = CsvImportFolder.sorted(folderFiles, sortByName)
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
                    if (isReady &&
                        (activity as? CsvImportActivity)?.idle == true
                    ) {
                        parseSelectedFile()
                    }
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
                    currencyAdapter.addAll(currencies)
                    binding.AccountTable.Currency.setSelection(
                        currencyAdapter.getPosition(
                            currencyViewModel.default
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
                    binding.AccountTable.Account.setSelection(
                        accountsAdapter.getPosition(viewModel.accountId)
                    )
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
        fileNameBinding.btnBrowse.setOnClickListener(this)
        binding.browseCsvFolder.setOnClickListener { chooseFolder.launch(folderUri) }
        binding.bankStatementChooseCategory.setOnClickListener {
            chooseStatementCategory.launch(null to null)
        }
        linkInputsWithLabels(binding.Table)
        linkInputsWithLabels(binding.csvAdvancedOptions)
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
        _binding = null
        _fileNameBinding = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setHasOptionsMenu(true)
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
                fileNameBinding.Filename.setText(displayName)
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

    @Deprecated("Deprecated in Java")
    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        inflater.inflate(R.menu.csv_parse, menu)
    }

    @Deprecated("Deprecated in Java")
    override fun onOptionsItemSelected(item: MenuItem) = if (item.itemId == R.id.PARSE_COMMAND) {
        parseSelectedFile()
        true
    } else {
        super.onOptionsItemSelected(item)
    }

    private fun parseSelectedFile() {
        val selected = uri ?: return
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

    val isReady: Boolean
        get() {
            val currentBinding = _binding ?: return false
            return uri != null &&
                currentBinding.AccountTable.Account.selectedItemId != AdapterView.INVALID_ROW_ID &&
                (
                    prefHandler.getBoolean(PrefKey.NEW_ACCOUNT_ENABLED, true) ||
                        currentBinding.AccountTable.Account.selectedItemId != 0L
                    )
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
                    currency = (parent.selectedItem as Currency).code
                }
                return
            }

            R.id.AccountType -> {
                if (viewModel.accountId == 0L) {
                    type = (parent.selectedItem as? SpinnerItem.Item<AccountType>)?.data
                }
                return
            }

            else -> {
                requireActivity().invalidateOptionsMenu()
                val selected = accountsAdapter.getItem(position)!!
                viewModel.accountId = selected.id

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

    val ignoreExistingTransactions: Boolean
        get() = binding.ignoreExistingTransactions.isChecked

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
