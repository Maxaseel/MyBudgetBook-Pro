/*   This file is part of My Expenses.
 *   My Expenses is free software: you can redistribute it and/or modify
 *   it under the terms of the GNU General Public License as published by
 *   the Free Software Foundation, either version 3 of the License, or
 *   (at your option) any later version.
 *
 *   My Expenses is distributed in the hope that it will be useful,
 *   but WITHOUT ANY WARRANTY; without even the implied warranty of
 *   MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *   GNU General Public License for more details.
 *
 *   You should have received a copy of the GNU General Public License
 *   along with My Expenses.  If not, see <http://www.gnu.org/licenses/>.
*/

package com.maxaseel.mybudgetpro.dialog;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import com.maxaseel.mybudgetpro.MyApplication;
import com.maxaseel.mybudgetpro.R;
import com.maxaseel.mybudgetpro.activity.BaseActivity;
import com.maxaseel.mybudgetpro.activity.ProtectedFragmentActivity;
import com.maxaseel.mybudgetpro.preference.PrefHandler;
import com.maxaseel.mybudgetpro.preference.PrefKey;
import com.maxaseel.mybudgetpro.util.Utils;

import java.util.Arrays;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDialog;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;

import static com.maxaseel.mybudgetpro.activity.ConstantsKt.IMPORT_FILENAME_REQUEST_CODE;
import static com.maxaseel.mybudgetpro.provider.ConstantsKt.KEY_UUID;

public class DialogUtils {
  private DialogUtils() {
  }

  public static void showPasswordDialog(final BaseActivity ctx, AppCompatDialog dialog,
                                        PasswordDialogUnlockedCallback callback, boolean fullScreen) {
    Window window = dialog.getWindow();
    if (fullScreen) {
      window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
      window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
      window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN |
          WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
      window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
      int secureFlag = ctx.getWindow().getAttributes().flags & WindowManager.LayoutParams.FLAG_SECURE;
      window.addFlags(secureFlag);
    } else {
      window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
    }
    dialog.show();
    if (callback == null) {
      callback = () -> {
        MyApplication.Companion.getInstance().unlock();
        ctx.showWindow();
      };
    }
    PasswordDialogListener passwordDialogListener = new PasswordDialogListener(ctx, dialog, callback);
    Button confirm = dialogButton(dialog, R.id.unlock_confirm, DialogInterface.BUTTON_POSITIVE);
    confirm.setOnClickListener(passwordDialogListener);
    Button forgot = dialogButton(dialog, R.id.unlock_forgot_password, DialogInterface.BUTTON_NEUTRAL);
    if (forgot != null) forgot.setOnClickListener(passwordDialogListener);
    EditText input = dialog.findViewById(R.id.password);
    PrefHandler preferences = ((MyApplication) ctx.getApplication()).getAppComponent().prefHandler();
    CheckBox biometricFuture = dialog.findViewById(R.id.biometric_future);
    if (biometricFuture != null) {
      biometricFuture.setChecked(preferences.getBoolean(PrefKey.BIOMETRIC_UNLOCK_FIRST, false));
      confirm.setEnabled(input.length() != 0);
      input.setOnEditorActionListener((view, action, event) ->
          action == EditorInfo.IME_ACTION_DONE && confirm.performClick());
    }
    input.addTextChangedListener(new TextWatcher() {
      @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
      @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
      @Override public void afterTextChanged(Editable text) {
        if (biometricFuture != null) confirm.setEnabled(text.length() != 0);
        if (!matchesAppPassword(preferences, input)) return;
        // Defer until text editing finishes, and recheck in case the input or dialog changed.
        input.post(() -> {
          if (dialog.isShowing() && !ctx.isFinishing() && !ctx.isDestroyed() &&
              matchesAppPassword(preferences, input)) {
            confirm.performClick();
          }
        });
      }
    });
  }

  private static boolean matchesAppPassword(PrefHandler preferences, EditText input) {
    if (!preferences.getBoolean(PrefKey.AUTO_CONFIRM_PASSWORD, false) ||
        Boolean.TRUE.equals(input.getTag()) || input.length() == 0) return false;
    String expected = preferences.getString(PrefKey.SET_PASSWORD, "");
    return !expected.isEmpty() && Utils.md5(input.getText().toString()).equals(expected);
  }

  private static Button dialogButton(AppCompatDialog dialog, int viewId, int which) {
    return dialog instanceof AlertDialog
        ? ((AlertDialog) dialog).getButton(which)
        : dialog.findViewById(viewId);
  }

  public static AppCompatDialog passwordDialog(Activity ctx, boolean cancelable, boolean offerBiometric) {
    if (offerBiometric) {
      AppCompatDialog dialog = new AppCompatDialog(ctx, R.style.MyAlertDialogTheme);
      dialog.supportRequestWindowFeature(Window.FEATURE_NO_TITLE);
      dialog.setContentView(R.layout.app_password_unlock);
      dialog.findViewById(R.id.password).setTag(Boolean.FALSE);
      TextView title = dialog.findViewById(R.id.unlock_app_title);
      title.setText(ctx.getApplicationInfo().loadLabel(ctx.getPackageManager()));
      dialog.setOnCancelListener(ignored -> ctx.moveTaskToBack(true));
      dialog.setCanceledOnTouchOutside(false);
      return dialog;
    }

    PrefHandler prefHandler = ((MyApplication) ctx.getApplication()).getAppComponent().prefHandler();
    final String securityQuestion = prefHandler.getString(PrefKey.SECURITY_QUESTION, "");
    AlertDialog.Builder builder = new MaterialAlertDialogBuilder(ctx);
    //noinspection InflateParams
    View view = LayoutInflater.from(builder.getContext()).inflate(R.layout.password_check, null);
    view.findViewById(R.id.password).setTag(Boolean.FALSE);
    builder.setTitle(R.string.password_prompt)
        .setView(view)
        .setOnCancelListener(dialog -> {
          if (cancelable) {
            dialog.dismiss();
          } else {
            ctx.moveTaskToBack(true);
          }
        });
    if (!securityQuestion.isEmpty()) {
      builder.setNeutralButton(R.string.password_lost, (dialog, id) -> {});
    }
    builder.setPositiveButton(android.R.string.ok, (dialog, id) -> {});
    if (cancelable) {
      builder.setNegativeButton(android.R.string.cancel, (dialog, which) -> dialog.dismiss());
    }
    return builder.create();
  }

  public interface PasswordDialogUnlockedCallback {
    void onPasswordDialogUnlocked();
  }

  static class PasswordDialogListener implements View.OnClickListener {
    private final AppCompatDialog dialog;
    private final BaseActivity ctx;
    private final PasswordDialogUnlockedCallback callback;

    public PasswordDialogListener(BaseActivity ctx, AppCompatDialog dialog,
                                  PasswordDialogUnlockedCallback callback) {
      this.dialog = dialog;
      this.ctx = ctx;
      this.callback = callback;
    }

    @Override
    public void onClick(View v) {
      PrefHandler prefHandler = ((MyApplication) ctx.getApplication()).getAppComponent().prefHandler();
      final String securityQuestion = prefHandler.getString(PrefKey.SECURITY_QUESTION,"");
      EditText input = dialog.findViewById(R.id.password);
      TextView error = dialog.findViewById(R.id.passwordInvalid);
      CheckBox biometricFuture = dialog.findViewById(R.id.biometric_future);
      if (v == dialogButton(dialog, R.id.unlock_forgot_password, DialogInterface.BUTTON_NEUTRAL)) {
        if (securityQuestion.isEmpty()) {
          error.setText(R.string.security_no_recovery_question);
          return;
        }
        boolean recovering = !Boolean.TRUE.equals(input.getTag());
        input.setTag(recovering);
        input.setText("");
        error.setText("");
        ((Button) v).setText(recovering ? android.R.string.cancel : R.string.password_lost);
        CharSequence prompt = recovering ? securityQuestion : ctx.getText(R.string.password_prompt);
        TextView promptView = dialog.findViewById(R.id.unlock_password_prompt);
        if (promptView != null) {
          promptView.setText(prompt);
          biometricFuture.setVisibility(recovering ? View.GONE : View.VISIBLE);
        } else {
          dialog.setTitle(prompt);
        }
      } else {
        String value = input.getText().toString();
        boolean isInSecurityQuestion = (Boolean) input.getTag();
        if (Utils.md5(value).equals(
                prefHandler.getString(isInSecurityQuestion ? PrefKey.SECURITY_ANSWER : PrefKey.SET_PASSWORD, ""))) {
          input.setText("");
          error.setText("");
          if (!isInSecurityQuestion && biometricFuture != null && prefHandler.isBiometricUnlockEnabled()) {
            prefHandler.putBoolean(PrefKey.BIOMETRIC_UNLOCK_FIRST, biometricFuture.isChecked());
          }
          if (isInSecurityQuestion) {
            prefHandler.putBoolean(PrefKey.BIOMETRIC_UNLOCK, false);
            prefHandler.putBoolean(PrefKey.BIOMETRIC_UNLOCK_FIRST, false);
            prefHandler.putBoolean(PrefKey.PROTECTION_LEGACY, false);
          }
          callback.onPasswordDialogUnlocked();
          if (isInSecurityQuestion) ctx.showDismissibleSnackBar(R.string.password_disabled_reenable);
          dialog.dismiss();
        } else {
          input.setText("");
          error.setText(isInSecurityQuestion ? R.string.password_security_answer_not_valid : R.string.password_not_valid);
        }
      }
    }
  }

  public static void configureEncoding(Spinner spinner, Context context, PrefHandler prefHandler, String prefName) {
    spinner.setSelection(
        Arrays.asList(context.getResources().getStringArray(R.array.pref_qif_export_file_encoding))
            .indexOf(prefHandler.getString(prefName, "UTF-8")));
  }

  public static void configureDelimiter(Spinner spinner, Context context, PrefHandler prefHandler, String prefName) {
    spinner.setSelection(
        Arrays.asList(context.getResources().getStringArray(R.array.pref_csv_import_delimiter_values))
            .indexOf(prefHandler.getString(prefName, ",")));
  }

  public static void openBrowse(Uri uri, Fragment fragment) {
    Intent intent = new Intent(Intent.ACTION_GET_CONTENT);//TODO implement preference that allows to use ACTION_OPEN_DOCUMENT
    intent.addCategory(Intent.CATEGORY_OPENABLE);

    intent.setType("*/*");

    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

    try {
      fragment.startActivityForResult(intent, IMPORT_FILENAME_REQUEST_CODE);
    } catch (ActivityNotFoundException e) {
      ((ProtectedFragmentActivity) fragment.getActivity()).showSnackBar(R.string.no_filemanager_installed, Snackbar.LENGTH_SHORT);
    } catch (SecurityException ex) {
      ((ProtectedFragmentActivity) fragment.getActivity()).showSnackBar(String.format(
              "Sorry, this destination does not accept %s request. Please select a different one.", intent.getAction()),
          Snackbar.LENGTH_SHORT);
    }
  }

  public static void showSyncUnlinkConfirmationDialog(FragmentActivity context, String syncAccountName, String uuid) {
    Bundle b = new Bundle();
    b.putString(ConfirmationDialogFragment.KEY_MESSAGE,
        context.getString(R.string.dialog_confirm_sync_unlink, syncAccountName));
    b.putString(KEY_UUID, uuid);
    b.putInt(ConfirmationDialogFragment.KEY_COMMAND_POSITIVE, R.id.SYNC_UNLINK_COMMAND);
    b.putInt(ConfirmationDialogFragment.KEY_POSITIVE_BUTTON_LABEL, R.string.menu_sync_unlink);
    ConfirmationDialogFragment.newInstance(b).show(context.getSupportFragmentManager(), "SYNC_UNLINK");
  }
}
