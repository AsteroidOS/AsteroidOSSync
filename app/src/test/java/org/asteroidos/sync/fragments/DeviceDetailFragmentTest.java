package org.asteroidos.sync.fragments;

import android.os.Bundle;
import android.widget.TextView;
import androidx.fragment.app.FragmentActivity;
import org.asteroidos.sync.R;
import org.asteroidos.sync.asteroid.IAsteroidDevice;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import java.text.NumberFormat;
import java.util.Locale;
import static org.junit.Assert.assertEquals;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "en")
public class DeviceDetailFragmentTest {
    public static class TestHostActivity extends FragmentActivity implements
            DeviceDetailFragment.OnDefaultDeviceUnselectedListener,
            DeviceDetailFragment.OnConnectRequestedListener,
            DeviceDetailFragment.OnAppSettingsClickedListener,
            DeviceDetailFragment.OnWeatherSettingsClickedListener,
            DeviceDetailFragment.OnUpdateListener {
        @Override
        protected void onCreate(Bundle savedInstanceState) {
            setTheme(R.style.AppTheme);
            super.onCreate(savedInstanceState);
        }

        @Override public void onDefaultDeviceUnselected() {}
        @Override public void onConnectRequested() {}
        @Override public void onDisconnectRequested() {}
        @Override public void onAppSettingsClicked() {}
        @Override public void onWeatherSettingsClicked() {}
        @Override public void onUpdateRequested() {}
    }

    private DeviceDetailFragment fragment;
    private TextView batteryText;

    @Before
    public void setUp() {
        TestHostActivity activity = Robolectric.buildActivity(TestHostActivity.class).setup().get();
        fragment = new DeviceDetailFragment();
        activity.getSupportFragmentManager().beginTransaction()
                .add(android.R.id.content, fragment)
                .commitNow();
        batteryText = fragment.requireView().findViewById(R.id.info_battery);
    }

    @Test
    public void initialBatteryDisplaysUnknownPlaceholder() {
        assertEquals("--%", batteryText.getText().toString());
    }

    @Test
    public void firstBatteryUpdateAppliesImmediately() {
        fragment.setBatteryPercentage(73);
        assertEquals("73%", batteryText.getText().toString());
        fragment.setBatteryPercentage(42);
        assertEquals("42%", batteryText.getText().toString());
    }

    @Test
    public void zeroAndHundredAreFormatted() {
        fragment.setBatteryPercentage(0);
        assertEquals("0%", batteryText.getText().toString());
        fragment.setBatteryPercentage(100);
        assertEquals("100%", batteryText.getText().toString());
    }

    @Test
    public void invalidBatteryShowsPlaceholder() {
        fragment.setBatteryPercentage(55);
        assertEquals("55%", batteryText.getText().toString());
        fragment.setBatteryPercentage(-1);
        assertEquals("--%", batteryText.getText().toString());
        fragment.setBatteryPercentage(101);
        assertEquals("--%", batteryText.getText().toString());
    }

    @Test
    public void disconnectAndConnectingResetBatteryToPlaceholder() {
        fragment.setStatus(IAsteroidDevice.ConnectionState.STATUS_CONNECTED);
        fragment.setBatteryPercentage(64);
        assertEquals("64%", batteryText.getText().toString());

        fragment.setStatus(IAsteroidDevice.ConnectionState.STATUS_DISCONNECTED);
        assertEquals("--%", batteryText.getText().toString());

        fragment.setStatus(IAsteroidDevice.ConnectionState.STATUS_CONNECTED);
        assertEquals("--%", batteryText.getText().toString());

        fragment.setBatteryPercentage(80);
        fragment.setStatus(IAsteroidDevice.ConnectionState.STATUS_CONNECTING);
        assertEquals("--%", batteryText.getText().toString());
    }

    @Test
    @Config(qualifiers = "fr")
    public void formatsPercentageUsingCurrentLocale() {
        fragment.setBatteryPercentage(82);
        assertEquals(NumberFormat.getPercentInstance(Locale.FRENCH).format(0.82),
                batteryText.getText().toString());
    }

    @Test
    public void batteryUpdateBeforeViewCreatedIsRetained() {
        DeviceDetailFragment detached = new DeviceDetailFragment();
        detached.setStatus(IAsteroidDevice.ConnectionState.STATUS_CONNECTED);
        detached.setBatteryPercentage(58);
        TestHostActivity activity = Robolectric.buildActivity(TestHostActivity.class).setup().get();
        activity.getSupportFragmentManager().beginTransaction()
                .add(android.R.id.content, detached)
                .commitNow();
        TextView text = detached.requireView().findViewById(R.id.info_battery);
        assertEquals("58%", text.getText().toString());
    }
}
