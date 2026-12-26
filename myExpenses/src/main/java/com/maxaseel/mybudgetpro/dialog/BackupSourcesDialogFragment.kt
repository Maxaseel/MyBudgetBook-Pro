package com.maxaseel.mybudgetpro.dialog

import android.app.Dialog
import android.content.DialogInterface
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.CheckBox
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import com.maxaseel.mybudgetpro.util.BackupFolder
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.BackupRestoreActivity
import com.maxaseel.mybudgetpro.util.ImportFileResultHandler

class BackupSourcesDialogFragment() : ImportSourceDialogFragment() {
    private lateinit var encrypt: CheckBox
    override val fullScreenIfNotLarge = true
    override val fullScreenTheme = R.style.BackupFullscreenDialog
    private var browser: BackupFolderBrowser? = null
    private val folderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) {
        it?.let { uri -> browser?.selected(uri) }
    }

    // Normally, it is recommended to pass configuration to fragment via setArguments,
    // but since we save uri in instance state, it is safe to set it in constructor
    constructor(data: Uri?) : this() {
        uri = data
    }

    override val layoutId = R.layout.backup_restore_dialog

    override fun setupDialogView(view: View) {
        super.setupDialogView(view)
        val backupRestoreActivity = requireActivity() as BackupRestoreActivity
        val selectorVisibility =
            if (backupRestoreActivity.calledExternally) {
                View.GONE
            } else {
                View.VISIBLE
            }
        val folderView = view.findViewById<View>(R.id.backup_folder_browser)
        folderView.visibility = selectorVisibility
        if (!backupRestoreActivity.calledExternally) {
            browser = BackupFolderBrowser(this, folderView, forBackup = false) { file ->
                try {
                    uri = file
                    filenameEditText.setText(requireContext().contentResolver.getDisplayName(file))
                    setButtonState()
                    if (isReady) {
                        onClick(requireDialog(), AlertDialog.BUTTON_POSITIVE)
                        dismiss()
                    } else Toast.makeText(requireContext(), R.string.backup_folder_unavailable, Toast.LENGTH_LONG).show()
                } catch (error: Exception) {
                    Toast.makeText(requireContext(), error.message, Toast.LENGTH_LONG).show()
                }
            }.also { it.onFolderClick { folderPicker.launch(it) } }
        }
        view.findViewById<View>(R.id.summary).visibility = View.GONE
        view.findViewById<View>(R.id.btn_browse).visibility = selectorVisibility
        encrypt = view.findViewById(R.id.encrypt_database)
        if (backupRestoreActivity.explicitEncryptChoice == null && prefHandler.encryptDatabase) {
            encrypt.isVisible = true
            encrypt.isChecked = true
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState)
        if (savedInstanceState == null && uri != null) {
            try {
                ImportFileResultHandler.handleFilenameRequestResult(this, uri)
            } catch (throwable: Throwable) {
                uri = null
                Toast.makeText(requireContext(), throwable.message, Toast.LENGTH_LONG).show()
                requireActivity().finish()
            }
        }
        return dialog
    }

    override val layoutTitle: String
        get() = getString(R.string.pref_restore_title)

    override val typeName = "Zip"
    override val prefKey = "backup_restore_file_uri"

    override fun checkTypeParts(mimeType: String, extension: String): Boolean =
        BackupFolder.isBackupName("backup.$extension") ||
            (extension.isEmpty() && mimeType in setOf("application/zip", "application/octet-stream"))

    override fun onResume() {
        super.onResume()
        browser?.refreshIfIdle()
    }

    override fun onDestroyView() {
        browser?.close()
        browser = null
        super.onDestroyView()
    }

    override fun onClick(dialog: DialogInterface, id: Int) {
        if (activity == null) {
            return
        }
        if (id == AlertDialog.BUTTON_POSITIVE) {
            val backupRestoreActivity = activity as BackupRestoreActivity
            val shouldEncrypt = backupRestoreActivity.explicitEncryptChoice
                ?: (prefHandler.encryptDatabase && encrypt.isChecked)
            backupRestoreActivity.onSourceSelected(
                uri!!,
                shouldEncrypt
            )
        } else {
            super.onClick(dialog, id)
        }
    }

    companion object {
        fun newInstance(data: Uri?): BackupSourcesDialogFragment = BackupSourcesDialogFragment(data)
    }
}
