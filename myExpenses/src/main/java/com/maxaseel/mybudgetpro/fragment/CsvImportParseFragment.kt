package com.maxaseel.mybudgetpro.fragment

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.EditText
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import java.text.DateFormat
import java.util.Date
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.CsvImportActivity
import com.maxaseel.mybudgetpro.activity.IMPORT_FILENAME_REQUEST_CODE
import com.maxaseel.mybudgetpro.activity.ProtectedFragmentActivity
import com.maxaseel.mybudgetpro.adapter.CurrencyAdapter
import com.maxaseel.mybudgetpro.adapter.GroupedSpinnerAdapter
import com.maxaseel.mybudgetpro.adapter.IdAdapter
import com.maxaseel.mybudgetpro.adapter.SpinnerItem
import com.maxaseel.mybudgetpro.databinding.FilenameBinding
import com.maxaseel.mybudgetpro.databinding.ImportCsvParseBinding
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
import com.maxaseel.mybudgetpro.ui.SpinnerHelper
import com.maxaseel.mybudgetpro.util.ImportFileResultHandler
import com.maxaseel.mybudgetpro.util.ImportFileResultHandler.FileNameHostFragment
import com.maxaseel.mybudgetpro.util.linkInputsWithLabels
import com.maxaseel.mybudgetpro.util.ui.checkNewAccountLimitation
import com.maxaseel.mybudgetpro.viewmodel.CurrencyViewModel
import com.maxaseel.mybudgetpro.viewmodel.ImportConfigurationViewModel
import com.maxaseel.mybudgetpro.viewmodel.data.AccountMinimal
import com.maxaseel.mybudgetpro.viewmodel.data.Currency
import com.maxaseel.mybudgetpro.viewmodel.data.Currency.Companion.create
import com.google.android.material.dialog.MaterialAlertDialogBuilder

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

    private data class CsvFile(val uri: Uri, val name: String, val modified: Long, val size: Long)

    private val chooseFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null && _binding != null) loadFolder(tree)
    }

    private fun loadFolder(tree: Uri) {
        val resolver = requireContext().contentResolver
        viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val documentId = DocumentsContract.getTreeDocumentId(tree)
                    val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, documentId)
                    val columns = arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                        DocumentsContract.Document.COLUMN_SIZE,
                        DocumentsContract.Document.COLUMN_MIME_TYPE
                    )
                    Result.success(
                        requireNotNull(resolver.query(children, columns, null, null, null)).use { cursor ->
                            buildList {
                                while (cursor.moveToNext()) {
                                    val name = cursor.getString(1) ?: continue
                                    val mime = cursor.getString(4)
                                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                                    if (!name.endsWith(".csv", ignoreCase = true) &&
                                        mime?.contains("csv", ignoreCase = true) != true
                                    ) continue
                                    add(
                                        CsvFile(
                                            DocumentsContract.buildDocumentUriUsingTree(tree, cursor.getString(0)),
                                            name,
                                            cursor.getLong(2),
                                            cursor.getLong(3)
                                        )
                                    )
                                }
                            }
                        }
                    )
                } catch (error: SecurityException) {
                    Result.failure(error)
                } catch (error: IllegalArgumentException) {
                    Result.failure(error)
                }
            }
            if (_binding == null) return@launch
            result.onSuccess { showFolderFiles(it, sortByName = false) }.onFailure {
                (requireActivity() as CsvImportActivity).showSnackBar(R.string.csv_folder_unavailable)
            }
        }
    }

    private fun showFolderFiles(files: List<CsvFile>, sortByName: Boolean) {
        val context = requireContext()
        val ordered = if (sortByName) files.sortedBy { it.name.lowercase() }
        else files.sortedByDescending { it.modified }
        val dateFormat = DateFormat.getDateTimeInstance(
            DateFormat.MEDIUM,
            DateFormat.SHORT,
            resources.configuration.locales[0]
        )
        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle(resources.getQuantityString(R.plurals.csv_folder_file_count, files.size, files.size))
            .setNegativeButton(android.R.string.cancel, null)
        if (files.isEmpty()) {
            dialog.setMessage(R.string.csv_folder_empty)
        } else {
            val labels = ordered.map { file ->
                val size = Formatter.formatFileSize(context, file.size)
                val metadata = if (file.modified > 0L) {
                    getString(R.string.csv_file_metadata, dateFormat.format(Date(file.modified)), size)
                } else {
                    size
                }
                "${file.name}\n$metadata"
            }.toTypedArray()
            dialog.setItems(labels) { _, index -> selectFile(ordered[index].uri) }
                .setNeutralButton(if (sortByName) R.string.csv_sort_by_date else R.string.csv_sort_by_name) { _, _ ->
                    showFolderFiles(files, !sortByName)
                }
        }
        dialog.show()
    }

    private fun selectFile(selected: Uri?) {
        try {
            uri = selected
            ImportFileResultHandler.handleFilenameRequestResult(this, selected)
        } catch (error: Throwable) {
            uri = null
            (requireActivity() as ProtectedFragmentActivity).showSnackBar(
                error.message ?: getString(R.string.csv_folder_unavailable)
            )
        }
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

        fileNameBinding.btnBrowse.setOnClickListener(this)
        binding.browseCsvFolder.setOnClickListener { chooseFolder.launch(null) }
        linkInputsWithLabels(binding.Table)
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

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, intent: Intent?) {
        if (requestCode == IMPORT_FILENAME_REQUEST_CODE) {
            if (resultCode == Activity.RESULT_OK && intent != null) {
                selectFile(intent.data)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        ImportFileResultHandler.handleFileNameHostOnResume(this, prefHandler)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (uri != null) {
            outState.putString(prefKey, uri.toString())
        }
        outState.putString(KEY_CURRENCY, currency)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)
        savedInstanceState?.getString(prefKey)?.toUri()?.let {
            val displayName = requireActivity().contentResolver.getDisplayName(it)
            uri = it
            fileNameBinding.Filename.setText(displayName)
        }
    }

    override fun onClick(v: View) {
        DialogUtils.openBrowse(uri, this)
    }

    override fun checkTypeParts(mimeType: String, extension: String): Boolean {
        if (extension == "csv") return true
        val typeParts = mimeType.split('/')
        if (typeParts.isEmpty()) return false
        return (typeParts[0] == "text") ||
            (typeParts.getOrNull(1)?.contains("csv") == true)
    }

    override val typeName = "CSV"

    @Deprecated("Deprecated in Java")
    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        inflater.inflate(R.menu.csv_parse, menu)
    }

    @Deprecated("Deprecated in Java")
    override fun onOptionsItemSelected(item: MenuItem) = if (item.itemId == R.id.PARSE_COMMAND) {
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
        (activity as? CsvImportActivity)?.parseFile(uri!!, delimiter[0], encoding)
        true
    } else {
        super.onOptionsItemSelected(item)
    }

    val isReady: Boolean
        get() {
            return uri != null && (
                prefHandler.getBoolean(PrefKey.NEW_ACCOUNT_ENABLED, true) ||
                    binding.AccountTable.Account.selectedItemId != 0L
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
