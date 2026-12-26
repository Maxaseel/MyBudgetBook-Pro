package com.maxaseel.mybudgetpro.dialog

import android.app.Dialog
import android.content.DialogInterface
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import com.maxaseel.mybudgetpro.util.BackupFolder
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.appcompat.app.AlertDialog
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.databinding.ConfirmBackupDialogBinding
import com.maxaseel.mybudgetpro.preference.PrefKey

class ConfirmBackupDialogFragment :
    DialogViewBinding<ConfirmBackupDialogBinding>(),
    DialogInterface.OnClickListener {

    override val fullScreenIfNotLarge = true
    override val fullScreenTheme = R.style.BackupFullscreenDialog

    private var browser: BackupFolderBrowser? = null
    private val folderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) {
        it?.let { uri -> browser?.selected(uri) }
    }

    interface ConfirmBackupDialogListener {
        fun onConfirmBackup(syncBackend: String?, fileName: String?)
        fun onCancelBackup()
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val args = requireArguments()
        val isProtected = args.getBoolean(KEY_IS_PROTECTED, false)
        val message = args.getCharSequence(KEY_MESSAGE) ?: ""
        val accounts = args.getStringArray(KEY_ACCOUNTS) ?: emptyArray()

        val builder = initBuilder {
            ConfirmBackupDialogBinding.inflate(it)
        }

        if (isProtected) {
            builder.setTitle(
                "${getString(R.string.menu_backup)} (${getString(R.string.encrypted)})"
            )
            builder.setIcon(R.drawable.ic_lock)
        } else {
            builder.setTitle(R.string.menu_backup)
        }

        binding.message.text = message
        val folderView = binding.root.findViewById<View>(R.id.backup_folder_browser)
        val lenient = args.getBoolean(KEY_LENIENT)
        folderView.visibility = if (lenient) View.GONE else View.VISIBLE
        if (!lenient) {
            browser = BackupFolderBrowser(this, folderView, forBackup = true).also {
                it.onFolderClick { folderPicker.launch(it) }
            }
            val date = LocalDateTime.now().format(DateTimeFormatter.ofPattern("uuuu.MM.dd-HHmmss", Locale.ROOT))
            folderView.findViewById<EditText>(R.id.backup_file_name).setText(
                getString(R.string.menu_backup) + " " + date
            )
        }

        when {
            accounts.isEmpty() -> {
                binding.saveToCloudCheckbox.visibility = View.GONE
                binding.backendSpinnerLayout.visibility = View.GONE
            }

            accounts.size == 1 -> {
                binding.saveToCloudCheckbox.visibility = View.VISIBLE
                binding.saveToCloudCheckbox.text =
                    getString(R.string.backup_save_to_sync_backend, accounts[0])
                binding.saveToCloudCheckbox.isChecked =
                    prefHandler.getBoolean(PrefKey.SAVE_TO_SYNC_BACKEND_CHECKED, false)
                binding.backendSpinnerLayout.visibility = View.GONE
            }

            else -> {
                binding.saveToCloudCheckbox.visibility = View.VISIBLE

                val adapter =
                    ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, accounts)
                binding.backendSpinner.setAdapter(adapter)

                val lastCloud = prefHandler.getString(PrefKey.LAST_MANUAL_BACKUP_CLOUD, null)
                val initialSelection = if (lastCloud != null && accounts.contains(lastCloud)) {
                    lastCloud
                } else {
                    accounts[0]
                }
                binding.backendSpinner.setText(initialSelection, false)

                val isInitiallyChecked =
                    prefHandler.getBoolean(PrefKey.SAVE_TO_SYNC_BACKEND_CHECKED, false)
                binding.saveToCloudCheckbox.isChecked = isInitiallyChecked
                binding.backendSpinnerLayout.visibility =
                    if (isInitiallyChecked) View.VISIBLE else View.GONE

                binding.saveToCloudCheckbox.setOnCheckedChangeListener { _, isChecked ->
                    binding.backendSpinnerLayout.visibility =
                        if (isChecked) View.VISIBLE else View.GONE
                }
            }
        }

        builder.setPositiveButton(R.string.menu_backup, this)
        builder.setNegativeButton(android.R.string.cancel, this)

        return builder.create()
    }

    override fun onStart() {
        super.onStart()
        browser?.refreshIfIdle()
        val alert = dialog as AlertDialog
        alert.getButton(AlertDialog.BUTTON_POSITIVE).apply {
            layoutParams = layoutParams.apply { width = android.view.ViewGroup.LayoutParams.MATCH_PARENT }
            setOnClickListener {
                val lenient = requireArguments().getBoolean(KEY_LENIENT)
                val field = binding.root.findViewById<EditText>(R.id.backup_file_name)
                if (!lenient && !BackupFolder.validBaseName(field.text.toString().trim())) {
                    field.error = getString(R.string.backup_invalid_file_name)
                    return@setOnClickListener
                }
                if (!lenient && browser?.writable != true) {
                    Toast.makeText(requireContext(), R.string.backup_folder_required, Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                onClick(alert, AlertDialog.BUTTON_POSITIVE)
                dismiss()
            }
        }
    }

    override fun onDestroyView() {
        browser?.close()
        browser = null
        super.onDestroyView()
    }

    override fun onClick(dialog: DialogInterface, which: Int) {
        val listener = activity as? ConfirmBackupDialogListener ?: return
        if (which == AlertDialog.BUTTON_POSITIVE) {
            val accounts = requireArguments().getStringArray(KEY_ACCOUNTS) ?: emptyArray()
            val syncBackend: String? = when {
                accounts.isEmpty() -> null

                accounts.size == 1 -> {
                    val checked = binding.saveToCloudCheckbox.isChecked
                    prefHandler.putBoolean(PrefKey.SAVE_TO_SYNC_BACKEND_CHECKED, checked)
                    if (checked) accounts[0] else null
                }

                else -> {
                    val checked = binding.saveToCloudCheckbox.isChecked
                    prefHandler.putBoolean(PrefKey.SAVE_TO_SYNC_BACKEND_CHECKED, checked)
                    if (checked) {
                        val chosen = binding.backendSpinner.text.toString()
                        if (chosen.isNotEmpty() && accounts.contains(chosen)) {
                            prefHandler.putString(PrefKey.LAST_MANUAL_BACKUP_CLOUD, chosen)
                            chosen
                        } else {
                            null
                        }
                    } else {
                        null
                    }
                }
            }
            val name = if (requireArguments().getBoolean(KEY_LENIENT)) null else
                binding.root.findViewById<EditText>(R.id.backup_file_name).text.toString().trim()
            listener.onConfirmBackup(syncBackend, name)
        } else {
            listener.onCancelBackup()
        }
    }

    override fun onCancel(dialog: DialogInterface) {
        (activity as? ConfirmBackupDialogListener)?.onCancelBackup()
    }

    companion object {
        private const val KEY_LENIENT = "lenient"
        private const val KEY_MESSAGE = "message"
        private const val KEY_IS_PROTECTED = "isProtected"
        private const val KEY_ACCOUNTS = "accounts"

        fun newInstance(
            message: CharSequence,
            isProtected: Boolean,
            accounts: Array<String>,
            lenient: Boolean
        ): ConfirmBackupDialogFragment = ConfirmBackupDialogFragment().apply {
            arguments = Bundle().apply {
                putBoolean(KEY_LENIENT, lenient)
                putCharSequence(KEY_MESSAGE, message)
                putBoolean(KEY_IS_PROTECTED, isProtected)
                putStringArray(KEY_ACCOUNTS, accounts)
            }
        }
    }
}
