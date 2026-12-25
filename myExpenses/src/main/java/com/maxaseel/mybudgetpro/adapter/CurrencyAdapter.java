package com.maxaseel.mybudgetpro.adapter;

import android.content.Context;
import android.widget.ArrayAdapter;

import com.maxaseel.mybudgetpro.R;
import com.maxaseel.mybudgetpro.viewmodel.data.Currency;

import androidx.annotation.NonNull;

public class CurrencyAdapter extends ArrayAdapter<Currency> {
  public CurrencyAdapter(@NonNull Context context, int resource) {
    super(context, resource, android.R.id.text1);
    setDropDownViewResource(androidx.appcompat.R.layout.support_simple_spinner_dropdown_item);
  }
}
