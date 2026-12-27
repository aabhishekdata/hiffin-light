package local.studio.light;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

public class MainActivity extends Activity {
    private final Handler main = new Handler(Looper.getMainLooper());
    private Spinner channel, group;
    private TextView status, kelvin;
    private Button power, off;
    private ColourWheel wheel;
    private EditText hueField, satField, levelField;
    private SeekBar levelBar, temperature;
    private boolean color = true;
    private int hue = 210, saturation = 100, level = 20;
    private boolean syncing, live, requestedPower;
    private int address;
    private BluetoothLeAdvertiser advertiser;
    private AdvertiseCallback active;
    private boolean starting, pending;
    private long nextSend;
    private final Runnable transmit = this::dispatch;
    private final Runnable stop = this::stopRadio;
    private final Runnable timeout = () -> disarm("Bluetooth timed out. Try again.");
    private final Runnable commit = this::readNumbers;

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private LinearLayout column(LinearLayout parent) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        if (parent != null) parent.addView(box);
        return box;
    }

    private TextView label(LinearLayout parent, String title, int size) {
        TextView text = new TextView(this);
        text.setText(title);
        text.setTextSize(size);
        text.setPadding(0, dp(14), 0, dp(6));
        text.setTextColor(0xfff4f3ef);
        parent.addView(text);
        return text;
    }

    private Button button(LinearLayout parent, String title, Runnable action) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(title);
        button.setOnClickListener(v -> action.run());
        parent.addView(button);
        return button;
    }

    private Spinner selector(LinearLayout row, String title, int count) {
        Spinner selector = new Spinner(this);
        String[] choices = new String[count];
        for (int i = 0; i < count; i++) {
            String value = count == 6 ? String.valueOf((char) ('A' + i)) : String.valueOf(i + 1);
            choices[i] = title + " " + value;
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, choices);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        selector.setAdapter(adapter);
        selector.setSelection(count - 1);
        selector.setContentDescription(title);
        row.addView(selector, new LinearLayout.LayoutParams(0, dp(52), 1));
        return selector;
    }


    private LinearLayout row(LinearLayout parent) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(row);
        return row;
    }

    private LinearLayout.LayoutParams share(int height) {
        return new LinearLayout.LayoutParams(0, dp(height), 1);
    }

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        ScrollView page = new ScrollView(this);
        page.setBackgroundColor(0xff111419);
        page.setFitsSystemWindows(true);
        LinearLayout body = column(null);
        body.setFocusableInTouchMode(true);
        body.setPadding(dp(18), dp(8), dp(18), dp(32));
        page.addView(body);
        LinearLayout header = row(body);
        label(header, "Studio Light", 22).setLayoutParams(share(64));
        power = button(header, "Turn on", () -> setPower(true));
        off = button(header, "Off", () -> setPower(false));
        off.setMinWidth(dp(62));
        LinearLayout targets = row(body);
        channel = selector(targets, "Channel", 100);
        group = selector(targets, "Group", 6);
        status = label(body, "Tap Turn on once for live control.", 14);
        status.setPadding(0, 0, 0, dp(4));
        status.setTextColor(0xffbbcad5);

        LinearLayout modes = row(body);
        Switch mode = new Switch(this);
        mode.setText("Colour mode");
        mode.setChecked(true);
        modes.addView(mode, share(48));
        LinearLayout colors = column(body);
        wheel = new ColourWheel(this, this::pick);
        colors.addView(wheel, -1, dp(256));
        presets(colors);
        LinearLayout whites = column(body);
        kelvin = label(whites, "5600 K", 22);
        temperature = slider(whites, "Temperature", 25, 90, 56);
        whites.setVisibility(View.GONE);

        LinearLayout values = row(body);
        hueField = field(values, "Hue °", 0, 359);
        satField = field(values, "Saturation %", 0, 100);
        levelField = field(values, "Brightness %", 1, 100);
        levelBar = slider(body, "Brightness", 1, 100, level);
        sync();
        mode.setOnCheckedChangeListener((v, checked) -> {
            color = checked;
            colors.setVisibility(color ? View.VISIBLE : View.GONE);
            whites.setVisibility(color ? View.GONE : View.VISIBLE);
            ((View) hueField.getParent()).setVisibility(colors.getVisibility());
            ((View) satField.getParent()).setVisibility(colors.getVisibility());
            sync();
            changed();
        });
        AdapterView.OnItemSelectedListener target = new AdapterView.OnItemSelectedListener() {
            public void onNothingSelected(AdapterView<?> parent) {}
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                if ((live || active != null) && address != targetId())
                    disarm("Target changed. Tap Turn on to resume.");
            }
        };
        channel.setOnItemSelectedListener(target);
        group.setOnItemSelectedListener(target);
        powerStyle();
        setContentView(page);
    }

    private void presets(LinearLayout parent) {
        String[] names = {"Red", "Orange", "Amber", "Yellow", "Lime", "Green", "Mint", "Cyan",
                "Sky", "Azure", "Blue", "Indigo", "Violet", "Magenta", "Pink", "Rose"};
        int[] hues = {0, 25, 43, 60, 90, 120, 153, 180, 196, 213, 240, 258, 278, 300, 326, 345};
        LinearLayout line = null;
        for (int i = 0; i < hues.length; i++) {
            if (i % 8 == 0) line = row(parent);
            int value = hues[i];
            ImageButton chip = new ImageButton(this);
            chip.setContentDescription(names[i]);
            chip.setTooltipText(names[i]);
            GradientDrawable fill = new GradientDrawable();
            fill.setColor(Color.HSVToColor(new float[]{value, 1, 1}));
            fill.setCornerRadius(dp(9));
            chip.setBackground(new android.graphics.drawable.InsetDrawable(fill, dp(4)));
            chip.setOnClickListener(v -> pick(value, 100));
            line.addView(chip, share(43));
        }
    }

    private EditText field(LinearLayout parent, String title, int min, int max) {
        LinearLayout box = column(null);
        parent.addView(box, new LinearLayout.LayoutParams(0, -2, 1));
        label(box, title, 13).setGravity(Gravity.CENTER);
        EditText field = new EditText(this);

        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(3)});
        field.setSelectAllOnFocus(true);
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_NUMBER);
        field.setGravity(Gravity.CENTER);
        field.setContentDescription(title + ", " + min + " to " + max);
        field.setImeOptions(EditorInfo.IME_ACTION_DONE);
        field.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            public void afterTextChanged(Editable s) {
                if (syncing) return;
                main.removeCallbacks(commit);
                if (s.length() == 0) return;
                int value = Integer.parseInt(s.toString());
                boolean valid = value >= min && value <= max;
                field.setError(valid ? null : "Enter " + min + " to " + max);
                if (valid) main.postDelayed(commit, 500);
            }
        });
        field.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_DONE) return false;
            readNumbers();
            if (field.getError() == null) {
                getSystemService(InputMethodManager.class).hideSoftInputFromWindow(v.getWindowToken(), 0);
                field.clearFocus();
            }
            return true;
        });
        field.setOnFocusChangeListener((v, focused) -> {
            if (!focused) {
                readNumbers();
                sync();
            }
        });
        box.addView(field);
        return field;
    }

    private void readNumbers() {
        main.removeCallbacks(commit);
        for (EditText field : new EditText[]{hueField, satField, levelField})
            if (field.length() == 0 || field.getError() != null) return;
        int h = Integer.parseInt(hueField.getText().toString());
        int s = Integer.parseInt(satField.getText().toString());
        int b = Integer.parseInt(levelField.getText().toString());
        if (h > 359 || s > 100 || b < 1 || b > 100) return;
        if (h == hue && s == saturation && b == level) return;
        hue = h;
        saturation = s;
        level = b;
        wheel.select(hue, saturation);
        levelBar.setProgress(level);
        changed();
    }

    private void pick(int h, int s) {
        hue = h;
        saturation = s;
        sync();
        changed();
    }

    private void sync() {
        main.removeCallbacks(commit);
        syncing = true;
        wheel.select(hue, saturation);
        levelBar.setProgress(level);
        setNumber(hueField, hue);
        setNumber(satField, saturation);
        setNumber(levelField, level);
        syncing = false;
    }

    private void setNumber(EditText field, int value) {
        String text = String.valueOf(value);
        field.setError(null);
        if (!text.contentEquals(field.getText())) field.setText(text);
    }

    private SeekBar slider(LinearLayout parent, String title, int min, int max, int initial) {
        SeekBar bar = new SeekBar(this);
        bar.setMin(min);
        bar.setMax(max);
        bar.setProgress(initial);
        bar.setContentDescription(title);
        bar.setMinimumHeight(dp(48));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int value, boolean user) {
                if (!user) return;
                if (b == temperature) kelvin.setText(value * 100 + " K");
                else {
                    level = value;
                    sync();
                }
                changed();
            }
            public void onStartTrackingTouch(SeekBar b) {}
            public void onStopTrackingTouch(SeekBar b) {}
        });
        parent.addView(bar);
        return bar;
    }

    private int targetId() {
        return channel.getSelectedItemPosition() * 6 + group.getSelectedItemPosition();
    }

    private boolean permitted() {
        return checkSelfPermission(Manifest.permission.BLUETOOTH_ADVERTISE)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void powerStyle() {
        power.setText(live ? "Live" : "Turn on");
        off.setTextColor(0xfff4f3ef);
        power.setTextColor(0xff111419);
        power.setBackgroundTintList(ColorStateList.valueOf(live ? 0xff94ded2 : 0xffffc575));
    }

    private void setPower(boolean on) {
        requestedPower = on;
        if (!permitted()) {
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_ADVERTISE}, 1);
            return;
        }
        readNumbers();
        sync();
        stopRadio();
        address = targetId();
        live = on;
        powerStyle();
        pending = true;
        dispatch();
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] grants) {
        super.onRequestPermissionsResult(code, permissions, grants);
        if (permitted()) setPower(requestedPower);
        else disarm("Allow Nearby devices to control the light.");
    }

    // Hold each colour long enough for several advertisements. Coalesce motion
    // while starting, and keep the final colour on air for the full burst.
    private void changed() {
        if (!live) return;
        pending = true;
        if (!starting && !main.hasCallbacks(transmit))
            main.postAtTime(transmit, Math.max(nextSend, SystemClock.uptimeMillis()));
    }

    private void dispatch() {
        if (!pending || starting) return;
        if (address != targetId()) {
            disarm("Target changed. Tap Turn on to resume.");
            return;
        }
        stopRadio();
        pending = false;
        BluetoothAdapter adapter = getSystemService(BluetoothManager.class).getAdapter();
        advertiser = adapter == null ? null : adapter.getBluetoothLeAdvertiser();
        if (advertiser == null || !permitted()) {
            disarm("Check Bluetooth and Nearby devices permission.");
            return;
        }
        byte[] payload = Light.broadcast(address / 6 + 1, address % 6, live, color, level,
                temperature.getProgress() * 100, hue, saturation);
        AdvertiseData data = new AdvertiseData.Builder()
                .addManufacturerData(Light.MANUFACTURER, payload).build();
        AdvertiseSettings settings = new AdvertiseSettings.Builder()
                .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
                .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
                .setConnectable(true).setTimeout(1500).build();
        active = new AdvertiseCallback() {
            @Override public void onStartSuccess(AdvertiseSettings settingsInEffect) {
                if (this != active) return;
                main.removeCallbacks(timeout);
                starting = false;
                nextSend = SystemClock.uptimeMillis() + 220;
                status.setText(live ? "Live · Changes send automatically" : "Off command sent");
                main.postDelayed(stop, 1300);
                if (pending) main.postAtTime(transmit, nextSend);
            }

            @Override public void onStartFailure(int error) {
                if (this != active) return;
                active = null;
                disarm("Bluetooth broadcast failed (" + error + "). Try again.");
            }
        };
        starting = true;
        main.postDelayed(timeout, 5000);
        try {
            advertiser.startAdvertising(settings, data, active);
        } catch (IllegalStateException | SecurityException ex) {
            disarm("Check Bluetooth and Nearby devices permission.");
        }
    }

    private void stopRadio() {
        main.removeCallbacks(stop);
        main.removeCallbacks(timeout);
        main.removeCallbacks(transmit);
        starting = false;
        AdvertiseCallback previous = active;
        active = null;
        if (previous != null && permitted()) {
            try { advertiser.stopAdvertising(previous); }
            catch (IllegalStateException | SecurityException ignored) { /* Radio unavailable */ }
        }
    }

    private void disarm(String message) {
        live = false;
        pending = false;
        stopRadio();
        powerStyle();
        status.setText(message);
    }

    @Override protected void onStop() {
        main.removeCallbacks(commit);
        disarm("Tap Turn on to resume live control.");
        readNumbers();
        sync();
        super.onStop();
    }
}
