package com.maxaseel.mybudgetpro.dialog

import android.net.Uri
import android.text.TextUtils
import android.text.format.Formatter
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.databinding.BackupFolderBrowserBinding
import com.maxaseel.mybudgetpro.util.AppDirHelper
import com.maxaseel.mybudgetpro.util.BackupFolder
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class BackupFolderBrowser(
    private val fragment: BaseDialogFragment,
    view: View,
    private val forBackup: Boolean,
    private val onFileSelected: ((Uri) -> Unit)? = null
) {
    private val binding = BackupFolderBrowserBinding.bind(view)
    private var job: Job? = null
    var writable = false
        private set

    init {
        binding.backupFileNameLayout.isVisible = forBackup
    }

    fun onFolderClick(open: (Uri?) -> Unit) {
        binding.backupFolder.setOnClickListener {
            open(BackupFolder.savedUri(fragment.requireContext()))
        }
    }

    fun selected(uri: Uri) = refresh(uri)

    fun refreshIfIdle() {
        if (job?.isActive != true) refresh()
    }

    private fun refresh(uri: Uri? = null) {
        job?.cancel()
        val context = fragment.requireContext()
        writable = false
        binding.backupFiles.removeAllViews()
        binding.backupFilesSummary.setText(R.string.backup_loading_files)
        job = fragment.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    uri?.let { BackupFolder.remember(context, it, forBackup) }
                    val shared = BackupFolder.shared(context)
                    val directory = shared ?: AppDirHelper.getAppDir(context).getOrNull()
                    require(directory == null || (directory.isDirectory && directory.canRead()))
                    Triple(
                        shared?.name,
                        shared?.let(AppDirHelper::isWritableDirectory) == true,
                        directory?.let(BackupFolder::files).orEmpty()
                    )
                }
            }
            result.onSuccess { (name, canWrite, files) ->
                writable = canWrite
                binding.backupFolder.text = name?.let { context.getString(R.string.backup_folder_selected, it) }
                    ?: context.getString(R.string.backup_choose_folder)
                binding.backupFilesSummary.text = if (files.isEmpty()) {
                    context.getString(R.string.onboarding_no_backups_found)
                } else context.resources.getQuantityString(R.plurals.backup_available_files, files.size, files.size)
                val dateFormat = DateFormat.getDateTimeInstance()
                files.forEach { file ->
                    val row = android.view.LayoutInflater.from(context)
                        .inflate(android.R.layout.simple_list_item_2, binding.backupFiles, false)
                    row.findViewById<TextView>(android.R.id.text1).apply {
                        text = file.name
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.MIDDLE
                        textDirection = View.TEXT_DIRECTION_FIRST_STRONG
                    }
                    val size = Formatter.formatFileSize(context, file.size)
                    row.findViewById<TextView>(android.R.id.text2).text =
                        if (file.modified > 0L) "${dateFormat.format(Date(file.modified))} ($size)" else size
                    onFileSelected?.let { select -> row.setOnClickListener { select(file.uri) } }
                    binding.backupFiles.addView(row)
                }
            }.onFailure {
                if (uri != null) {
                    Toast.makeText(context, R.string.backup_folder_unavailable, Toast.LENGTH_LONG).show()
                    refresh()
                } else binding.backupFilesSummary.setText(R.string.backup_folder_unavailable)
            }
        }
    }

    fun close() { job?.cancel() }
}
