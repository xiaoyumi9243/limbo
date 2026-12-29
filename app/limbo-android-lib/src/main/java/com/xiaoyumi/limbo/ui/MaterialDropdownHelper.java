package com.xiaoyumi.limbo.ui;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.Spinner;

import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * Replaces the legacy grey Spinner widgets of the machine editor with Material 3
 * exposed-dropdown fields, while keeping the original Spinner instances alive (hidden)
 * so all existing adapter/selection/database logic keeps working unchanged.
 */
public final class MaterialDropdownHelper {

    private MaterialDropdownHelper() {
    }

    public static void attachAll(final Activity activity, View root) {
        if (activity == null || root == null)
            return;
        final List<Spinner> spinners = new ArrayList<>();
        collectSpinners(root, spinners);
        if (spinners.isEmpty())
            return;

        final List<Binding> bindings = new ArrayList<>();
        for (Spinner spinner : spinners) {
            Binding binding = replace(activity, spinner);
            if (binding != null)
                bindings.add(binding);
        }
        if (bindings.isEmpty())
            return;

        final Handler handler = new Handler(Looper.getMainLooper());
        final Runnable sync = new Runnable() {
            @Override
            public void run() {
                if (activity.isFinishing()
                        || (android.os.Build.VERSION.SDK_INT >= 17 && activity.isDestroyed()))
                    return;
                for (Binding binding : bindings)
                    binding.sync();
                handler.postDelayed(this, 350);
            }
        };
        handler.post(sync);
    }

    private static void collectSpinners(View view, List<Spinner> out) {
        if (view instanceof Spinner) {
            out.add((Spinner) view);
            return;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++)
                collectSpinners(group.getChildAt(i), out);
        }
    }

    private static Binding replace(Activity activity, Spinner spinner) {
        ViewGroup parent = (ViewGroup) spinner.getParent();
        if (parent == null)
            return null;

        final MaterialAutoCompleteTextView dropdown =
                new MaterialAutoCompleteTextView(activity);
        dropdown.setInputType(InputType.TYPE_NULL);
        dropdown.setFocusable(false);
        dropdown.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        dropdown.setGravity(Gravity.CENTER_VERTICAL);
        dropdown.setSingleLine(true);
        dropdown.setBackground(null);

        TextInputLayout layout = new TextInputLayout(activity);
        layout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        layout.setEndIconMode(TextInputLayout.END_ICON_DROPDOWN_MENU);
        layout.setHintEnabled(false);
        layout.addView(dropdown, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        final Binding binding = new Binding(spinner, layout, dropdown);

        dropdown.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (spinner.isEnabled())
                    dropdown.showDropDown();
            }
        });
        dropdown.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> parentView, View view, int position, long id) {
                spinner.setSelection(position);
                binding.lastPosition = position;
            }
        });

        int index = parent.indexOfChild(spinner);
        ViewGroup.LayoutParams oldParams = spinner.getLayoutParams();
        ViewGroup.LayoutParams params;
        if (oldParams instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams src = (LinearLayout.LayoutParams) oldParams;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(src.width, src.height, src.weight);
            lp.setMargins(src.leftMargin, src.topMargin, src.rightMargin, src.bottomMargin);
            params = lp;
        } else {
            params = new ViewGroup.LayoutParams(oldParams.width, oldParams.height);
        }
        if (params.width == 0 && params.height != 0) {
            // spinners using layout_weight keep their weight via the copied params
        }
        // hide the legacy spinner but keep it in the hierarchy for all existing logic
        spinner.setVisibility(View.INVISIBLE);
        spinner.setLayoutParams(new LinearLayout.LayoutParams(0, 0));
        parent.addView(layout, index, params);
        return binding;
    }

    private static final class Binding {
        final Spinner spinner;
        final TextInputLayout layout;
        final MaterialAutoCompleteTextView dropdown;
        Object lastAdapter;
        int lastCount = -1;
        int lastPosition = -2;
        boolean lastEnabled = true;

        Binding(Spinner spinner, TextInputLayout layout, MaterialAutoCompleteTextView dropdown) {
            this.spinner = spinner;
            this.layout = layout;
            this.dropdown = dropdown;
        }

        void sync() {
            Object adapter = spinner.getAdapter();
            int count = adapter == null ? 0 : spinner.getCount();
            if (adapter != lastAdapter || count != lastCount) {
                lastAdapter = adapter;
                lastCount = count;
                List<String> items = new ArrayList<>();
                for (int i = 0; i < count; i++) {
                    Object item = spinner.getItemAtPosition(i);
                    items.add(item == null ? "" : item.toString());
                }
                final int itemHeight = Math.round(56
                        * layout.getResources().getDisplayMetrics().density);
                final int padH = Math.round(20
                        * layout.getResources().getDisplayMetrics().density);
                final int padV = Math.round(14
                        * layout.getResources().getDisplayMetrics().density);
                ArrayAdapter<String> arrayAdapter = new ArrayAdapter<String>(
                        layout.getContext(), com.limbo.emu.lib.R.layout.item_material_dropdown,
                        android.R.id.text1, items) {
                    @Override
                    public View getView(int position, View convertView, ViewGroup parent) {
                        View view = super.getView(position, convertView, parent);
                        // MaterialAutoCompleteTextView occasionally measures
                        // its dropdown rows with the popup's own height, which
                        // collapsed the list into unclickable strips. A fixed
                        // AbsListView row height keeps every options tappable.
                        view.setLayoutParams(new android.widget.AbsListView.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT, itemHeight));
                        view.setMinimumHeight(itemHeight);
                        view.setPadding(padH, padV, padH, padV);
                        return view;
                    }
                };
                dropdown.setAdapter(arrayAdapter);
                lastPosition = -2;
            }

            int position = spinner.getSelectedItemPosition();
            Object selected = position >= 0 ? spinner.getItemAtPosition(position) : null;
            if (position != lastPosition && selected != null) {
                lastPosition = position;
                dropdown.setText(selected.toString(), false);
            }

            boolean enabled = spinner.isEnabled();
            if (enabled != lastEnabled) {
                lastEnabled = enabled;
                layout.setEnabled(enabled);
                dropdown.setEnabled(enabled);
                layout.setAlpha(enabled ? 1f : 0.6f);
            }
        }
    }
}
