package cz.xlisto.elektrodroid;


import static cz.xlisto.elektrodroid.utils.FragmentChange.Transaction.ALPHA;
import static cz.xlisto.elektrodroid.utils.FragmentChange.Transaction.MOVE;

import android.content.ClipData;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Menu;
import android.graphics.drawable.GradientDrawable;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import eightbitlab.com.blurview.BlurView;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.IntentCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.navigation.NavigationView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import cz.xlisto.elektrodroid.modules.settings.SettingsFragment;
import cz.xlisto.elektrodroid.dialogs.SubscriptionPointDialogFragment;
import cz.xlisto.elektrodroid.modules.aboutme.AboutMeFragment;
import cz.xlisto.elektrodroid.modules.backup.BackupFragment;
import cz.xlisto.elektrodroid.modules.backup.GoogleDriveFragment;
import cz.xlisto.elektrodroid.modules.backup.PendingBackupUploadScheduler;
import cz.xlisto.elektrodroid.modules.dashboard.DashBoardFragment;
import cz.xlisto.elektrodroid.modules.dashboard.NewDashBoardFragment;
import cz.xlisto.elektrodroid.modules.exportimportpricelist.ExportPriceListFragment;
import cz.xlisto.elektrodroid.modules.exportimportpricelist.ImportPriceListFragment;
import cz.xlisto.elektrodroid.modules.help.HelpFragment;
import cz.xlisto.elektrodroid.modules.graphcolor.GraphColorFragment;
import cz.xlisto.elektrodroid.modules.graphmonth.GraphMonthFragment;
import cz.xlisto.elektrodroid.modules.hdo.HdoAddEditFragmentAbstract;
import cz.xlisto.elektrodroid.modules.hdo.HdoFragment;
import cz.xlisto.elektrodroid.modules.hdo.HdoSiteFragment;
import cz.xlisto.elektrodroid.modules.hdo.HdoUpdateHelper;
import cz.xlisto.elektrodroid.modules.hdo.PreCodesUpdateScheduler;
import cz.xlisto.elektrodroid.modules.invoice.InvoiceAddEditAbstractFragment;
import cz.xlisto.elektrodroid.modules.invoice.InvoiceDetailFragment;
import cz.xlisto.elektrodroid.modules.invoice.InvoiceFragment;
import cz.xlisto.elektrodroid.modules.invoice.InvoiceListFragment;
import cz.xlisto.elektrodroid.modules.invoice.InvoiceTabFragment;
import cz.xlisto.elektrodroid.modules.monthlyreading.MonthlyReadingAddEditFragmentAbstract;
import cz.xlisto.elektrodroid.modules.monthlyreading.MonthlyReadingAddFragment;
import cz.xlisto.elektrodroid.modules.monthlyreading.MonthlyReadingDetailFragment;
import cz.xlisto.elektrodroid.modules.monthlyreading.MonthlyReadingFragment;
import cz.xlisto.elektrodroid.modules.monthlyreading.MonthlyReadingSettingsFragment;
import cz.xlisto.elektrodroid.modules.payment.PaymentAddEditFragmentAbstract;
import cz.xlisto.elektrodroid.modules.payment.PaymentFragment;
import cz.xlisto.elektrodroid.modules.widgets.WidgetNavigationHelper;
import cz.xlisto.elektrodroid.modules.widgets.WidgetPointResolver;
import cz.xlisto.elektrodroid.models.SubscriptionPointModel;
import cz.xlisto.elektrodroid.modules.pricelist.PriceListAddFragment;
import cz.xlisto.elektrodroid.modules.pricelist.PriceListCompareBoxFragment;
import cz.xlisto.elektrodroid.modules.pricelist.PriceListDetailFragment;
import cz.xlisto.elektrodroid.modules.pricelist.PriceListEditFragment;
import cz.xlisto.elektrodroid.modules.pricelist.PriceListFragment;
import cz.xlisto.elektrodroid.modules.pricelist.download.DownloadPriceListFragment;
import cz.xlisto.elektrodroid.modules.pricelist.pdf.PdfImportSelectionFragment;
import cz.xlisto.elektrodroid.modules.pricelist.pdf.SupportedPriceListsFragment;
import cz.xlisto.elektrodroid.modules.subscriptionpoint.AnnualGraphFullscreenFragment;
import cz.xlisto.elektrodroid.modules.subscriptionpoint.SubscriptionPointAddFragment;
import cz.xlisto.elektrodroid.modules.subscriptionpoint.SubscriptionPointEditFragment;
import cz.xlisto.elektrodroid.modules.subscriptionpoint.SubscriptionPointFragment;
import cz.xlisto.elektrodroid.ownview.MyBottomNavigationView;
import cz.xlisto.elektrodroid.permission.Permissions;
import cz.xlisto.elektrodroid.services.HdoNotice;
import cz.xlisto.elektrodroid.services.MonthlyReadingReminderNotice;
import cz.xlisto.elektrodroid.shp.ShPDashBoard;
import cz.xlisto.elektrodroid.shp.ShPHdo;
import cz.xlisto.elektrodroid.utils.AppReviewHelper;
import cz.xlisto.elektrodroid.utils.AppUpdateHelper;

import android.util.Log;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import cz.xlisto.elektrodroid.shp.ShPMainActivity;
import cz.xlisto.elektrodroid.shp.ShPSettings;
import cz.xlisto.elektrodroid.utils.DetectScreenMode;
import cz.xlisto.elektrodroid.utils.FragmentChange;
import cz.xlisto.elektrodroid.utils.NetworkUtil;
import cz.xlisto.elektrodroid.utils.SubscriptionPoint;

import android.view.ViewGroup;

import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.google.android.material.color.MaterialColors;

import cz.xlisto.elektrodroid.ui.AppBarScrollManager;
import cz.xlisto.elektrodroid.ui.FloatingNavManager;
import cz.xlisto.elektrodroid.ui.OnPaddingChangeListener;
import cz.xlisto.elektrodroid.ui.OnTopBarOffsetChangeListener;

/**
 * Hlavní aktivita aplikace Elektrodroid.
 * <p>
 * Spravuje:
 * - Navigaci mezi fragmenty pomocí spodního navigačního panelu a drawer menu
 * - Výběr a správu odběrných míst
 * - Sledování síťového připojení pro synchronizaci záloh
 * - Obnovení orientace obrazovky a ukládání stavu
 * - Zobrazení notifikací HDO
 * <p>
 * Implementuje {@link MonthlyReadingFragment.OnShowRegulPriceListener} pro
 * interakci s fragmentem měsíčního čtení.
 */
public class MainActivity extends AppCompatActivity implements MonthlyReadingFragment.OnShowRegulPriceListener {

    private static final String ACTUAL_FRAGMENT = "actualFragment";
    private static final String ACTUAL_SELECTED_ITEM_INDEX = "actualSelectedItemIndex";
    private Fragment actualFragment;
    private MyBottomNavigationView myBottomNavigationView;
    private NavigationView myNavigationView;
    private View floatingNavCard;
    private View floatingLeftNavCard;
    private FloatingNavManager floatingNavManager;
    private AppBarScrollManager appBarScrollManager;
    private BlurView blurView;
    private int statusBarInsetTop = 0;
    private int navBarInsetBottom = 0;
    private int navBarInsetLeft = 0;
    private int navBarInsetRight = 0;
    private int imeInsetBottom = 0;
    private boolean insetsInitialized = false;
    private DrawerLayout drawerLayout;
    private ActionBarDrawerToggle drawerToggle;
    private Toolbar toolbar;
    private TextView toolbarTitle, toolbarSubtitle;
    private ShPMainActivity shPMainActivity;
    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback pendingUploadNetworkCallback;
    private int orientation, selectedItemIndex = -1;
    private boolean isSyncingBottomNav = false;
    private boolean secondClick = false;
    private boolean selectionNavigationActive = false;
    @Nullable
    private Runnable selectionNavigationAction;
    private AppUpdateHelper appUpdateHelper;


    /**
     * Inicializuje hlavní aktivitu, nastaví režim edge-to-edge, plovoucí navigaci, toolbar,
     * posluchače systémových insetů, sledování síťové konektivity a obnoví nebo zobrazí výchozí fragment.
     *
     * @param savedInstanceState Uložený stav aktivity při obnovení, nebo {@code null} při prvním spuštění
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        setupPendingUploadScheduler();
        schedulePendingBackupUploadIfNeeded();
        HdoUpdateHelper.checkHdoValidityAndShowDialogIfNeeded(this);
        PreCodesUpdateScheduler.schedulePreCodesUpdate(this);
        AppReviewHelper.checkAndPromptReview(this);

        ActivityResultLauncher<IntentSenderRequest> updateActivityResultLauncher = registerForActivityResult(
                new ActivityResultContracts.StartIntentSenderForResult(),
                result -> {
                    if (result.getResultCode() != RESULT_OK) {
                        Log.w("MainActivity", "Update flow failed code: " + result.getResultCode());
                    }
                }
        );
        appUpdateHelper = new AppUpdateHelper(this, updateActivityResultLauncher);
        appUpdateHelper.checkForUpdate(false);
        setConfiguration(getResources().getConfiguration());
        myBottomNavigationView = findViewById(R.id.myBottomNavigation);
        if (myBottomNavigationView != null) {
            ViewCompat.setOnApplyWindowInsetsListener(myBottomNavigationView, (v, insets) -> {
                v.setPadding(0, 0, 0, 0);
                if (v instanceof ViewGroup vg) {
                    for (int i = 0; i < vg.getChildCount(); i++) {
                        vg.getChildAt(i).setPadding(0, 0, 0, 0);
                    }
                }
                return insets;
            });
        }
        myNavigationView = findViewById(R.id.navigationView);
        floatingNavCard = findViewById(R.id.floatingNavCard);
        floatingLeftNavCard = findViewById(R.id.floatingLeftNavCard);
        floatingNavManager = new FloatingNavManager(this, myBottomNavigationView, floatingNavCard);
        appBarScrollManager = new AppBarScrollManager(
                findViewById(R.id.appBarLayout),
                findViewById(R.id.statusBarScrim),
                hiddenPx -> {
                    notifyTopBarOffsetChanged(hiddenPx);
                    return kotlin.Unit.INSTANCE;
                }
        );
        appBarScrollManager.setHideOnScrollEnabled(new ShPSettings(getApplicationContext()).isHideAppBarOnScroll());
        setupBlurView();

        updateAppBarBackgroundAndSystemBars();

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.drawer_layout), (v, insets) -> {
            Insets sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            boolean changed = !insetsInitialized
                    || statusBarInsetTop != sysBars.top
                    || navBarInsetBottom != sysBars.bottom
                    || navBarInsetLeft != sysBars.left
                    || navBarInsetRight != sysBars.right
                    || imeInsetBottom != ime.bottom;
            insetsInitialized = true;
            if (!changed) {
                return insets;
            }
            statusBarInsetTop = sysBars.top;
            navBarInsetBottom = sysBars.bottom;
            navBarInsetLeft = sysBars.left;
            navBarInsetRight = sysBars.right;
            imeInsetBottom = ime.bottom;

            updateTopBarPadding();
            updateFloatingNavCardMargins();
            notifyPaddingChanged();
            return insets;
        });

        NavigationView navigationView = findViewById(R.id.nav_view);
        setupNavigationDrawerInsets(navigationView);
        shPMainActivity = new ShPMainActivity(getApplicationContext());

        //Horní toolbar + zobrazení tlačítka
        toolbar = findViewById(R.id.toolbar);
        toolbar.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            int newHeight = bottom - top;
            int oldHeight = oldBottom - oldTop;
            if (newHeight > 0 && newHeight != oldHeight) {
                toolbar.post(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        updateTopBarPadding();
                        notifyPaddingChanged();
                    }
                });
            }
        });
        drawerLayout = findViewById(R.id.drawer_layout);
        toolbarTitle = toolbar.findViewById(R.id.toolbar_title);
        toolbarSubtitle = toolbar.findViewById(R.id.toolbar_subtitle);
        setSupportActionBar(toolbar);
        drawerToggle = new ActionBarDrawerToggle(this,
                drawerLayout, toolbar,
                R.string.ano,
                R.string.ano);
        drawerLayout.addDrawerListener(drawerToggle);
        drawerLayout.addDrawerListener(new DrawerLayout.SimpleDrawerListener() {
            @Override
            public void onDrawerSlide(@NonNull View drawerView, float slideOffset) {
                if (slideOffset > 0f) {
                    showAppBar(true);
                }
            }


            @Override
            public void onDrawerOpened(@NonNull View drawerView) {
                showAppBar(true);
            }
        });
        drawerToggle.syncState();
        getSupportFragmentManager().addOnBackStackChangedListener(() -> {
            updateAppBarNavigationIcon();
            syncNavigationSelectionForCurrentFragment();
            showAppBar(true);
        });
        getSupportFragmentManager().registerFragmentLifecycleCallbacks(new FragmentManager.FragmentLifecycleCallbacks() {
            @Override
            public void onFragmentViewCreated(@NonNull FragmentManager fm, @NonNull Fragment f, @NonNull View v, @Nullable Bundle savedInstanceState) {
                if (f.getId() == R.id.fragmentContainerView) {
                    if (v.getBackground() == null) {
                        v.setBackgroundColor(MaterialColors.getColor(v, android.R.attr.colorBackground));
                    }
                    v.setClickable(true);
                }
            }


            @Override
            public void onFragmentResumed(@NonNull FragmentManager fm, @NonNull Fragment f) {
                if (f.getId() == R.id.fragmentContainerView) {
                    syncNavigationSelectionForCurrentFragment();
                }
            }
        }, false);

        //spodní lišta
        myBottomNavigationView.setOnItemSelectedListener(item -> {
            if (isSyncingBottomNav) {
                return true;
            }
            return selectMainNavigationItem(item.getItemId(), navigationView, true);
        });

        //levá lišta
        myNavigationView.setNavigationItemSelectedListener(item ->
                selectMainNavigationItem(item.getItemId(), navigationView, false)
        );

        //navigační menu
        navigationView.setNavigationItemSelectedListener(item -> {
            boolean handled = false;
            Fragment newFragment = null;
            int itemId = item.getItemId();
            if (itemId == R.id.menu_dashboard) {
                selectMainNavigationItem(R.id.meni_dashboard, navigationView, false);
                drawerLayout.closeDrawer(GravityCompat.START, true);
                return true;
            }
            if (itemId == R.id.menu_price_list) {
                selectMainNavigationItem(R.id.meni_prices, navigationView, false);
                drawerLayout.closeDrawer(GravityCompat.START, true);
                return true;
            }
            if (itemId == R.id.menu_monthly_reads) {
                selectMainNavigationItem(R.id.meni_monthly_readings, navigationView, false);
                drawerLayout.closeDrawer(GravityCompat.START, true);
                return true;
            }
            if (itemId == R.id.menu_subscription_points) {
                selectMainNavigationItem(R.id.meni_subscription_points, navigationView, false);
                drawerLayout.closeDrawer(GravityCompat.START, true);
                return true;
            }
            if (itemId == R.id.menu_invoices) {
                selectMainNavigationItem(R.id.meni_invoice, navigationView, false);
                drawerLayout.closeDrawer(GravityCompat.START, true);
                return true;
            }
            if (itemId == R.id.menu_compare_price_list) {
                uncheckedBottomNavigation();
                newFragment = PriceListCompareBoxFragment.newInstance();
                setToolbarTitle(getResources().getString(R.string.compare_price_list));
                handled = true;
            } else if (itemId == R.id.menu_hdo) {
                uncheckedBottomNavigation();
                newFragment = HdoFragment.newInstance();
                setToolbarTitle(getResources().getString(R.string.hdo_times));
                handled = true;
            } else if (itemId == R.id.menu_backup) {
                uncheckedBottomNavigation();
                newFragment = BackupFragment.newInstance();
                setToolbarTitle(getResources().getString(R.string.backup1));
                handled = true;
            } else if (itemId == R.id.menu_google_drive) {
                uncheckedBottomNavigation();
                newFragment = GoogleDriveFragment.newInstance();
                setToolbarTitle(getResources().getString(R.string.google_drive));
                handled = true;
            } else if (itemId == R.id.menu_graph_month) {
                uncheckedBottomNavigation();
                newFragment = GraphMonthFragment.newInstance();
                setToolbarTitle(getResources().getString(R.string.graph_month));
                handled = true;
            } else if (itemId == R.id.menu_graph_color) {
                uncheckedBottomNavigation();
                newFragment = GraphColorFragment.newInstance();
                setToolbarTitle(getResources().getString(R.string.graph_color));
                handled = true;
            } else if (itemId == R.id.menu_import_price_list) {
                uncheckedBottomNavigation();
                newFragment = ImportPriceListFragment.newInstance();
                setToolbarTitle(getResources().getString(R.string.import_price_list));
                handled = true;
            } else if (itemId == R.id.menu_export_price_list) {
                uncheckedBottomNavigation();
                newFragment = ExportPriceListFragment.newInstance();
                setToolbarTitle(getResources().getString(R.string.export_price_list));
                handled = true;
            } else if (itemId == R.id.menu_help) {
                uncheckedBottomNavigation();
                newFragment = HelpFragment.newInstance();
                setToolbarTitle(getResources().getString(R.string.help));
                handled = true;
            } else if (itemId == R.id.menu_about_me) {
                uncheckedBottomNavigation();
                newFragment = AboutMeFragment.newInstance();
                setToolbarTitle(getResources().getString(R.string.about_me));
                handled = true;
            } else if (itemId == R.id.menu_rate_app) {
                AppReviewHelper.requestReview(MainActivity.this, true);
                handled = true;
            }
            if (newFragment != null) {
                actualFragment = newFragment;
                FragmentChange.replace(MainActivity.this, actualFragment, ALPHA);
            }
            drawerLayout.closeDrawer(GravityCompat.START, true);
            return handled;
        });
        if (handleHdoNotificationIntent(getIntent(), navigationView)) {
            return;
        }
        if (handleMonthlyReadingReminderIntent(getIntent(), navigationView)) {
            return;
        }
        boolean handledPdf = savedInstanceState == null && handlePriceListPdfIntent(getIntent(), navigationView);
        boolean handledWidgetIntent = !handledPdf && handleWidgetNavigationIntent(getIntent(), navigationView);
        if (!handledPdf && !handledWidgetIntent) {
            if (savedInstanceState != null) {
                actualFragment = getSupportFragmentManager().getFragment(savedInstanceState, ACTUAL_FRAGMENT);
                selectedItemIndex = savedInstanceState.getInt(ACTUAL_SELECTED_ITEM_INDEX, -1);
                if (selectedItemIndex >= 0 && selectedItemIndex < myNavigationView.getMenu().size()) {
                    myNavigationView.setCheckedItem(myNavigationView.getMenu().getItem(selectedItemIndex).setChecked(true));
                } else {
                    uncheckAllMenuItems(myNavigationView.getMenu());
                }
            } else {
                actualFragment = MonthlyReadingFragment.newInstance();
                //myBottomNavigationView.setSelectedItemId(shPMainActivity.get(ACTUAL_FRAGMENT, R.id.meni_monthly_readings));
                syncBottomNavigationSelection(R.id.meni_monthly_readings);
                myNavigationView.setCheckedItem(myNavigationView.getMenu().getItem(2).setChecked(true));
                shPMainActivity.set(ACTUAL_FRAGMENT, R.id.meni_monthly_readings);
                FragmentChange.replace(this, actualFragment, ALPHA);
            }
        }
        startHdoService();

        /*
         * Akce kliknutí na tlačítko zpět
         * Pokud je otevřený drawer, zavře ho
         * Pokud je otevřený podřízený fragment, vrátí se o fragment zpět
         * Pokud je otevřený hlavní fragment a je poslední, ukončí aplikaci
         */
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                DrawerLayout drawer = findViewById(R.id.drawer_layout);
                if (drawer.isDrawerOpen(GravityCompat.START)) {
                    drawer.closeDrawer(GravityCompat.START);
                } else {
                    int pf = getSupportFragmentManager().getBackStackEntryCount();
                    if (pf > 0) {
                        getSupportFragmentManager().popBackStack();//vrácení o fragment zpět, když je nějaký
                    } else if (!secondClick) {
                        secondClick = true;
                        Toast.makeText(getApplication(), getResources().getString(R.string.alert_app_end), Toast.LENGTH_SHORT).show();
                        drawerLayout.postDelayed(() -> secondClick = false, 2000);
                    } else {
                        finish();
                    }
                }
                invalidateOptionsMenu();
            }
        });
        if (!handledWidgetIntent) {
            setToolbarTitle(shPMainActivity.get(ShPMainActivity.PRIMARY_TITLE, getResources().getString(R.string.month_reads)));
            setToolbarSubtitle(shPMainActivity.get(ShPMainActivity.SECONDARY_TITLE, ""));
        }

        //při rotaci se skryje detail měsíčního odečtu a zobrazí se seznam
        Fragment fragment = getSupportFragmentManager().findFragmentByTag("MonthlyReadingDetailFragment");
        if (fragment != null && DetectScreenMode.isLandscape(getApplicationContext())) {
            getSupportFragmentManager().popBackStack();
        }

        //posluchač na zavření dialogového okna s nastavením
        getSupportFragmentManager().setFragmentResultListener(SettingsFragment.FLAG_UPDATE_SETTINGS_FOR_ACTIVITY, this,
                (requestKey, result) -> setVisibilityNavigation());
        updateAppBarNavigationIcon();
    }


    /**
     * Zpracuje nový příchozí {@link Intent} u již běžící instance aktivity
     * (např. po kliknutí na notifikaci HDO, připomenutí měsíčního odečtu nebo domovský widget).
     *
     * @param intent Nový příchozí intent
     */
    @Override
    protected void onNewIntent(@NonNull Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        NavigationView navigationView = findViewById(R.id.nav_view);
        if (handlePriceListPdfIntent(intent, navigationView)) {
            return;
        }
        if (handleHdoNotificationIntent(intent, navigationView)) {
            return;
        }
        if (handleMonthlyReadingReminderIntent(intent, navigationView)) {
            return;
        }
        handleWidgetNavigationIntent(intent, navigationView);
    }


    /**
     * Otevře import PDF ceníků předaných jinou aplikací.
     */
    private boolean handlePriceListPdfIntent(@Nullable Intent intent, @NonNull NavigationView navigationView) {
        if (intent == null || (intent.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) {
            return false;
        }

        String action = intent.getAction();
        String type = intent.getType();
        boolean multiple = Intent.ACTION_SEND_MULTIPLE.equals(action);
        if ((!"application/pdf".equals(type) && !(multiple && ("application/*".equals(type) || "*/*".equals(type))))
                || !(multiple || Intent.ACTION_SEND.equals(action) || Intent.ACTION_VIEW.equals(action))) {
            return false;
        }

        List<?> attachments;
        try {
            if (multiple) {
                attachments = IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri.class);
                if (attachments == null || attachments.isEmpty()) {
                    ArrayList<Uri> clipUris = new ArrayList<>();
                    ClipData clipData = intent.getClipData();
                    if (clipData != null) {
                        for (int index = 0; index < clipData.getItemCount(); index++) {
                            clipUris.add(clipData.getItemAt(index).getUri());
                        }
                    }
                    attachments = clipUris;
                }
            } else {
                Uri uri = Intent.ACTION_VIEW.equals(action)
                        ? intent.getData()
                        : IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri.class);
                attachments = Collections.singletonList(uri);
            }
        } catch (RuntimeException exception) {
            Log.w("MainActivity", "Neplatná příloha sdíleného PDF", exception);
            attachments = Collections.emptyList();
        }

        ArrayList<Uri> pdfUris = new ArrayList<>();
        boolean skippedAttachment = false;
        for (Object attachment : attachments) {
            if (attachment instanceof Uri uri && ContentResolver.SCHEME_CONTENT.equals(uri.getScheme())
                    && Permissions.getInstance().isPermissionStorageRead(this, uri)) {
                if (!pdfUris.contains(uri)) {
                    pdfUris.add(uri);
                }
            } else {
                skippedAttachment = true;
            }
        }
        if (skippedAttachment || pdfUris.isEmpty()) {
            Toast.makeText(this, R.string.pdf_import_error_detail_read_failed, Toast.LENGTH_LONG).show();
        }
        if (pdfUris.isEmpty()) {
            return false;
        }

        navigationView.setCheckedItem(R.id.menu_price_list);
        uncheckAllMenuItems(myNavigationView.getMenu());
        myNavigationView.getMenu().findItem(R.id.meni_prices).setChecked(true);
        myBottomNavigationView.getMenu().findItem(R.id.meni_prices).setChecked(true);
        selectedItemIndex = 1;
        shPMainActivity.set(ACTUAL_FRAGMENT, R.id.meni_prices);
        actualFragment = PriceListFragment.newInstanceForPdfImport(pdfUris);
        FragmentChange.replace(this, actualFragment, ALPHA);
        setToolbarTitle(getString(R.string.price_lists));
        drawerLayout.closeDrawer(GravityCompat.START, true);
        return true;
    }


    /**
     * Při návratu aktivity do popředí aktualizuje viditelnost navigačních panelů,
     * naplánuje odeslání čekajících záloh a ověří stav probíhající aktualizace aplikace.
     */
    @Override
    protected void onResume() {
        super.onResume();
        //nastavení viditelnosti levé a spodní lišty podle orientace obrazovky
        setVisibilityNavigation();
        schedulePendingBackupUploadIfNeeded();
        if (appUpdateHelper != null) {
            appUpdateHelper.checkResumeUpdate();
        }
    }


    /**
     * Odregistruje síťový callback a posluchače aktualizací aplikace při rušení aktivity.
     */
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (connectivityManager != null && pendingUploadNetworkCallback != null) {
            connectivityManager.unregisterNetworkCallback(pendingUploadNetworkCallback);
        }
        if (appUpdateHelper != null) {
            appUpdateHelper.unregisterListener();
        }
        if (appBarScrollManager != null) {
            appBarScrollManager.release();
        }
    }


    /**
     * Vrátí instanci pomocné třídy pro správu aktualizací aplikace přes Google Play.
     *
     * @return Instance {@link AppUpdateHelper}
     */
    public AppUpdateHelper getAppUpdateHelper() {
        return appUpdateHelper;
    }


    /**
     * Uloží index vybrané položky navigace a instanci aktuálně zobrazeného fragmentu.
     *
     * @param outState Bundle pro uložení stavu aktivity
     */
    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(ACTUAL_SELECTED_ITEM_INDEX, selectedItemIndex);

        //uložení instance aktuálního fragmentu
        if (actualFragment != null && actualFragment.isAdded() && !actualFragment.isDetached())
            getSupportFragmentManager().putFragment(outState, ACTUAL_FRAGMENT, actualFragment);
    }


    /**
     * Vytvoří instanci fragmentu přehledu podle volby uživatele (nový nebo původní přehled).
     *
     * @return Instance {@link NewDashBoardFragment} nebo {@link DashBoardFragment}
     */
    private Fragment createDashboardFragment() {
        ShPDashBoard shPDashBoard = new ShPDashBoard(getApplicationContext());
        boolean useNewDashboard = shPDashBoard.get(ShPDashBoard.USE_NEW_DASHBOARD, true);
        return useNewDashboard ? NewDashBoardFragment.newInstance() : DashBoardFragment.newInstance();
    }


    /**
     * Vytvoří položky v hlavním menu toolbaru (výběr odběrného místa, přepnutí přehledu a nastavení aplikace).
     *
     * @param menu Cílové menu toolbaru
     * @return {@code true} pro zobrazení menu
     */
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, 0, Menu.NONE, getResources().getString(R.string.subscription_point));
        menu.add(0, 2, Menu.NONE, getResources().getString(R.string.switch_to_old_dashboard));
        menu.add(0, 1, Menu.NONE, getResources().getString(R.string.settings_app));
        return true;
    }


    /**
     * Zpracuje výběr položky v menu toolbaru nebo kliknutí na tlačítko zpět v AppBaru.
     *
     * @param item Vybraná položka menu
     * @return {@code true}, pokud byla událost obsloužena
     */
    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home && getSupportFragmentManager().getBackStackEntryCount() > 0) {
            getSupportFragmentManager().popBackStack();
            return true;
        }
        if (item.getItemId() == 0) {
            SubscriptionPointDialogFragment.newInstance()
                    .show(getSupportFragmentManager(), SubscriptionPointDialogFragment.class.getSimpleName());
            return true;
        }
        if (item.getItemId() == 1) {
            if (isSettingsFragmentVisible()) {
                return true;
            }
            uncheckedBottomNavigation();
            actualFragment = SettingsFragment.newInstance();
            FragmentChange.replace(MainActivity.this, actualFragment, MOVE, true);
            displayToolbarTitle(getResources().getString(R.string.settings_app));
            return true;
        }
        if (item.getItemId() == 2) {
            ShPDashBoard shPDashBoard = new ShPDashBoard(getApplicationContext());
            boolean currentlyNew = shPDashBoard.get(ShPDashBoard.USE_NEW_DASHBOARD, true);
            shPDashBoard.set(ShPDashBoard.USE_NEW_DASHBOARD, !currentlyNew);
            actualFragment = createDashboardFragment();
            FragmentChange.replace(MainActivity.this, actualFragment, ALPHA);
            setToolbarTitle(getResources().getString(R.string.dashboard));
            invalidateOptionsMenu();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }


    /**
     * Dynamicky upraví viditelnost položky pro přepnutí odběrného místa a přepnutí verze přehledu v menu toolbaru.
     * Položka pro odběrné místo je viditelná pouze u podporovaných fragmentů a pokud existuje více než jedno odběrné místo.
     * Položka pro přepnutí přehledu je viditelná pouze tehdy, když je zobrazen přehled (starý nebo nový).
     *
     * @param menu Menu toolbaru před zobrazením
     * @return Výsledek volání nadřazené metody
     */
    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        //Seznam fragmentů, pro které je volba odběrného místa v menu povolená
        List<String> visibleFragmentsTags = Arrays.asList(
                "BackupFragment",
                "GoogleDriveFragment",
                "ExportPriceListFragment",
                "ImportPriceListFragment",
                "DashBoardFragment",
                "NewDashBoardFragment",
                "MonthlyReadingFragment",
                "MonthlyReadingSettingsFragment",
                "PriceListFragment",
                "PriceListDetailFragment",
                "GraphColorFragment",
                "GraphMonthFragment",
                "HdoFragment",
                "HdoSiteFragment",
                "InvoiceFragment",
                "InvoiceListFragment",
                "SubscriptionPointFragment",
                "PaymentFragment",
                "HelpFragment",
                "AboutMeFragment",
                "SettingsViewDialogFragment",
                "SettingsFragment"
        );
        //kontrola, zda-li je některý fragment zobrazen
        boolean isFragmentVisible = false;
        for (String tag : visibleFragmentsTags) {
            Fragment fragment = getSupportFragmentManager().findFragmentByTag(tag);
            if (fragment != null && fragment.isVisible()) {
                isFragmentVisible = true;
                break;
            }
        }
        //zobrazí položku menu, pokud je některý fragment zobrazen a existuje více než 1 odběrné místo
        MenuItem item = menu.findItem(0);
        if (item != null) {
            int countSubscriptionPoints = SubscriptionPoint.count(getApplicationContext());
            item.setVisible(countSubscriptionPoints > 1 && isFragmentVisible);
        }

        MenuItem switchDashboardItem = menu.findItem(2);
        if (switchDashboardItem != null) {
            Fragment oldDashboard = getSupportFragmentManager().findFragmentByTag("DashBoardFragment");
            Fragment newDashboard = getSupportFragmentManager().findFragmentByTag("NewDashBoardFragment");
            boolean isOldVisible = oldDashboard != null && oldDashboard.isVisible();
            boolean isNewVisible = newDashboard != null && newDashboard.isVisible();
            switchDashboardItem.setVisible(isOldVisible || isNewVisible);
            if (isNewVisible) {
                switchDashboardItem.setTitle(R.string.switch_to_old_dashboard);
            } else if (isOldVisible) {
                switchDashboardItem.setTitle(R.string.switch_to_new_dashboard);
            }
        }
        return super.onPrepareOptionsMenu(menu);
    }


    /**
     * Akce při změně orientace obrazovky
     *
     * @param newConfig nová konfigurace
     */
    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        setConfiguration(newConfig);
        showAppBar(false);
        setVisibilityNavigation();
    }


    /**
     * Nastaví orientaci obrazovky
     *
     * @param newConfig nová konfigurace
     */
    private void setConfiguration(@NonNull Configuration newConfig) {
        if (newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE)
            orientation = Configuration.ORIENTATION_LANDSCAPE;
        else
            orientation = Configuration.ORIENTATION_PORTRAIT;
    }


    /**
     * Nastaví viditelnost spodního a levého plovoucího navigačního panelu podle aktuální orientace
     * obrazovky a uživatelského nastavení.
     */
    private void setVisibilityNavigation() {
        ShPSettings shPSettings = new ShPSettings(getApplicationContext());
        boolean showBottomNavigation = shPSettings.get(ShPSettings.SHOW_BOTTOM_NAVIGATION, true);
        boolean showLeftNavigation = shPSettings.get(ShPSettings.SHOW_LEFT_NAVIGATION, true);

        boolean isPortrait = orientation == Configuration.ORIENTATION_PORTRAIT;
        int bottomVisibility = isPortrait && showBottomNavigation ? View.VISIBLE : View.GONE;
        if (floatingNavCard != null) {
            floatingNavCard.setVisibility(bottomVisibility);
        }
        if (myBottomNavigationView != null) {
            myBottomNavigationView.setVisibility(bottomVisibility);
        }
        View bottomScrim = findViewById(R.id.bottomScrim);
        if (bottomScrim != null) {
            bottomScrim.setVisibility(bottomVisibility);
        }

        boolean showLeftReplacement = orientation == Configuration.ORIENTATION_LANDSCAPE
                && (showBottomNavigation || showLeftNavigation);
        if (floatingLeftNavCard != null) {
            floatingLeftNavCard.setVisibility(showLeftReplacement ? View.VISIBLE : View.GONE);
        }
        if (myNavigationView != null) {
            myNavigationView.setVisibility(showLeftReplacement ? View.VISIBLE : View.GONE);
        }
        if (appBarScrollManager != null) {
            appBarScrollManager.setHideOnScrollEnabled(shPSettings.isHideAppBarOnScroll());
        }
        syncNavigationSelectionForCurrentFragment();
        notifyPaddingChanged();
    }


    /**
     * Určuje, zda je aktivní režim postranní navigace (orientace na šířku nebo skrytý spodní panel).
     *
     * @return {@code true}, pokud se místo spodního panelu používá postranní navigace
     */
    public boolean isNavRail() {
        return orientation == Configuration.ORIENTATION_LANDSCAPE
                || (myBottomNavigationView != null && myBottomNavigationView.getVisibility() != View.VISIBLE);
    }


    /**
     * Určuje, zda zařízení odpovídá rozměrům tabletu ({@code smallestScreenWidthDp >= 600}).
     *
     * @return {@code true}, pokud jde o tablet
     */
    public boolean isTablet() {
        return getResources().getConfiguration().smallestScreenWidthDp >= 600;
    }


    /**
     * Vrátí aktuální spodní inset systémové navigační lišty v pixelech.
     *
     * @return Spodní inset v pixelech
     */
    public int getEffectiveNavBarInsetBottom() {
        return navBarInsetBottom;
    }


    /**
     * Vrátí aktuální levý inset systémových lišt nebo výřezu displeje v pixelech.
     *
     * @return Levý inset v pixelech
     */
    public int getEffectiveNavBarInsetLeft() {
        return navBarInsetLeft;
    }


    /**
     * Vrátí aktuální pravý inset systémových lišt nebo výřezu displeje v pixelech.
     *
     * @return Pravý inset v pixelech
     */
    public int getEffectiveNavBarInsetRight() {
        return navBarInsetRight;
    }


    /**
     * Vrátí aktuální spodní inset softwarové klávesnice (IME) v pixelech.
     *
     * @return Spodní inset klávesnice v pixelech ({@code 0}, pokud není zobrazena)
     */
    public int getImeInsetBottom() {
        return imeInsetBottom;
    }


    /**
     * Přepne spodní plovoucí navigační panel do kompaktního nebo plného zobrazení
     * a při zapnutém skrývání horní lišty synchronně skryje nebo zobrazí AppBar.
     *
     * @param compact {@code true} pro kompaktní režim (bez popisků) a případné skrytí AppBaru,
     *                {@code false} pro plnou výšku a zobrazení AppBaru
     */
    public void setBottomNavCompact(boolean compact) {
        if (floatingNavManager != null) {
            floatingNavManager.setCompact(compact);
        }
        if (appBarScrollManager != null) {
            appBarScrollManager.setHidden(compact, true);
        }
    }


    /**
     * Zobrazí horní AppBar zpět do výchozí polohy (např. při změně fragmentu nebo otevření menu).
     *
     * @param animate {@code true} pro plynulou animaci, {@code false} pro okamžité zobrazení
     */
    public void showAppBar(boolean animate) {
        if (appBarScrollManager != null) {
            appBarScrollManager.show(animate);
        }
    }


    /**
     * Vrátí aktuální zasunutí horního AppBaru v pixelech ({@code 0} při plném zobrazení).
     *
     * @return Zasunutí výšky toolbaru v pixelech
     */
    public int getAppBarHiddenOffsetPx() {
        return appBarScrollManager != null ? appBarScrollManager.getCurrentHiddenOffsetPx() : 0;
    }


    /**
     * Vrátí aktuální spodní odsazení (v pixelech) od spodní hrany obrazovky nad plovoucí navigační panel
     * nebo nad zobrazenou softwarovou klávesnici (IME), podle toho, co je vyšší.
     *
     * @return Spodní odsazení v pixelech
     */
    public int getBottomPanelMarginPx() {
        int panelMargin = floatingNavManager != null
                ? floatingNavManager.getBottomPanelMarginPx()
                : (navBarInsetBottom + (int) (100 * getResources().getDisplayMetrics().density));
        return Math.max(panelMargin, imeInsetBottom);
    }


    /**
     * Aktualizuje spodní margin plovoucích akčních tlačítek (FAB) ve všech viditelných fragmentech
     * podle aktuální výšky spodního navigačního panelu.
     *
     * @param marginPx Požadované základní spodní odsazení nad navigačním panelem v pixelech
     */
    public void updateBottomPanelMarginValue(int marginPx) {
        List<Fragment> fragments = getSupportFragmentManager().getFragments();
        float density = getResources().getDisplayMetrics().density;
        int targetFabMarginBottom = marginPx + (int) (4 * density);
        for (Fragment f : fragments) {
            if (f != null && f.isVisible() && f.getView() != null) {
                View fab = f.getView().findViewById(R.id.fab);
                if (fab == null) {
                    fab = f.getView().findViewById(R.id.fabHdo);
                }
                if (fab != null) {
                    ViewGroup.MarginLayoutParams fabLp = (ViewGroup.MarginLayoutParams) fab.getLayoutParams();
                    if (fabLp != null && fabLp.bottomMargin != targetFabMarginBottom) {
                        fabLp.bottomMargin = targetFabMarginBottom;
                        fab.setLayoutParams(fabLp);
                    }
                }
            }
        }
    }


    /**
     * Nastaví průhledný přechod (gradient) pozadí horní lišty ({@code appBarLayout}) a vypne {@link BlurView}.
     */
    private void setupBlurView() {
        blurView = findViewById(R.id.blurView);
        if (blurView != null) {
            blurView.setBackgroundColor(android.graphics.Color.TRANSPARENT);
            blurView.setBlurEnabled(false);
        }

        View appBarLayout = findViewById(R.id.appBarLayout);
        if (appBarLayout == null) return;

        int surfaceColor = MaterialColors.getColor(
                appBarLayout,
                com.google.android.material.R.attr.colorSurface,
                0
        );
        GradientDrawable appBarGradient = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{
                        surfaceColor,
                        surfaceColor,
                        surfaceColor,
                        surfaceColor,
                        surfaceColor,
                        surfaceColor,
                        surfaceColor,
                        surfaceColor,
                        ColorUtils.setAlphaComponent(surfaceColor, 244),
                        ColorUtils.setAlphaComponent(surfaceColor, 128),
                        ColorUtils.setAlphaComponent(surfaceColor, 0)
                }
        );
        appBarLayout.setBackground(appBarGradient);

        Toolbar appToolbar = toolbar != null ? toolbar : findViewById(R.id.toolbar);
        if (appToolbar != null) {
            appToolbar.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        }
    }


    /**
     * Vrátí aktuální výšku toolbaru v pixelech. Pokud toolbar ještě nebyl rozvržen,
     * načte výchozí hodnotu atributu {@code actionBarSize} z aktuálního motivu
     * (v režimu na šířku 48 dp, na výšku 56 dp), aby nedocházelo k rozhození horního
     * zarovnání mezi seznamem a detailem.
     *
     * @return Výška toolbaru v pixelech
     */
    private int getToolbarHeightPx() {
        Toolbar tb = toolbar != null ? toolbar : findViewById(R.id.toolbar);
        if (tb != null && tb.getHeight() > 0) {
            return tb.getHeight();
        }
        TypedValue tv = new TypedValue();
        if (getTheme().resolveAttribute(androidx.appcompat.R.attr.actionBarSize, tv, true)) {
            return TypedValue.complexToDimensionPixelSize(tv.data, getResources().getDisplayMetrics());
        }
        float density = getResources().getDisplayMetrics().density;
        return (int) (56 * density);
    }


    /**
     * Vrátí celkovou výšku horní lišty včetně stavového řádku (status baru) v pixelech.
     *
     * @return Celková výška horní lišty v pixelech
     */
    public int getTopBarTotalHeight() {
        return statusBarInsetTop + getToolbarHeightPx();
    }


    /**
     * Nastaví aplikaci systémových insetů (stavová lišta, navigační lišta a výřez displeje)
     * pro vysouvací navigační menu ({@link NavigationView}), aby nedocházelo k překryvu hlavičky
     * ani spodních položek seznamu.
     *
     * @param navigationView Instance vysouvacího {@link NavigationView}
     */
    private void setupNavigationDrawerInsets(@Nullable NavigationView navigationView) {
        if (navigationView == null) return;

        View headerView = navigationView.getHeaderCount() > 0 ? navigationView.getHeaderView(0) : null;
        View headerContent = headerView != null ? headerView.findViewById(R.id.navHeaderContent) : null;
        int baseHeaderStart = headerContent != null ? headerContent.getPaddingStart() : 0;
        int baseHeaderTop = headerContent != null ? headerContent.getPaddingTop() : 0;
        int baseHeaderEnd = headerContent != null ? headerContent.getPaddingEnd() : 0;
        int baseHeaderBottom = headerContent != null ? headerContent.getPaddingBottom() : 0;

        View menuView = navigationView.findViewById(com.google.android.material.R.id.design_navigation_view);
        int baseMenuStart = menuView != null ? menuView.getPaddingStart() : 0;
        int baseMenuTop = menuView != null ? menuView.getPaddingTop() : 0;
        int baseMenuEnd = menuView != null ? menuView.getPaddingEnd() : 0;
        int baseMenuBottom = menuView != null ? menuView.getPaddingBottom() : 0;
        if (menuView instanceof ViewGroup vg) {
            vg.setClipToPadding(false);
        }

        ViewCompat.setOnApplyWindowInsetsListener(navigationView, (v, insets) -> {
            Insets sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            boolean isRtl = v.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
            int startInset = isRtl ? sysBars.right : sysBars.left;

            if (headerContent != null) {
                int targetStart = baseHeaderStart + startInset;
                int targetTop = baseHeaderTop + sysBars.top;
                if (headerContent.getPaddingStart() != targetStart
                        || headerContent.getPaddingTop() != targetTop
                        || headerContent.getPaddingEnd() != baseHeaderEnd
                        || headerContent.getPaddingBottom() != baseHeaderBottom) {
                    headerContent.setPaddingRelative(targetStart, targetTop, baseHeaderEnd, baseHeaderBottom);
                }
            }
            if (menuView != null) {
                int targetStart = baseMenuStart + startInset;
                int targetBottom = baseMenuBottom + sysBars.bottom;
                if (menuView.getPaddingStart() != targetStart
                        || menuView.getPaddingTop() != baseMenuTop
                        || menuView.getPaddingEnd() != baseMenuEnd
                        || menuView.getPaddingBottom() != targetBottom) {
                    menuView.setPaddingRelative(targetStart, baseMenuTop, baseMenuEnd, targetBottom);
                }
            }
            return insets;
        });
    }


    /**
     * Vrátí celkovou šířku levého plovoucího navigačního panelu včetně systémového insetu a odsazení.
     * Pokud levý panel není zobrazen, vrací pouze levý systémový inset.
     *
     * @return Celkové levé odsazení v pixelech
     */
    public int getLeftNavTotalWidth() {
        if (!isNavRail() || floatingLeftNavCard == null || floatingLeftNavCard.getVisibility() != View.VISIBLE) {
            return getEffectiveNavBarInsetLeft();
        }
        float density = getResources().getDisplayMetrics().density;
        int cardWidth = floatingLeftNavCard.getWidth() > 0 ? floatingLeftNavCard.getWidth() : (int) (56 * density);
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) floatingLeftNavCard.getLayoutParams();
        int leftMargin = lp != null ? lp.leftMargin : (getEffectiveNavBarInsetLeft() + (int) (16 * density));
        return leftMargin + cardWidth + (int) (12 * density);
    }


    /**
     * Aktualizuje vzhled systémových lišt (světlé/tmavé ikony podle aktuálního motivu)
     * a nastaví pozadí horního AppBaru.
     */
    public void updateAppBarBackgroundAndSystemBars() {
        boolean isDarkTheme = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        WindowInsetsControllerCompat windowInsetsController = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        windowInsetsController.setAppearanceLightStatusBars(!isDarkTheme);
        windowInsetsController.setAppearanceLightNavigationBars(!isDarkTheme);

        View appBarLayout = findViewById(R.id.appBarLayout);
        if (appBarLayout != null) {
            appBarLayout.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        }

        setupBlurView();
        updateFloatingNavigationSurfaceColors(isDarkTheme);
        if (appBarScrollManager != null) {
            int surfaceColor = appBarLayout != null
                    ? MaterialColors.getColor(appBarLayout, com.google.android.material.R.attr.colorSurface, android.graphics.Color.WHITE)
                    : MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurface, android.graphics.Color.WHITE);
            appBarScrollManager.updateSurfaceColors(surfaceColor);
        }
    }


    /**
     * Odvodí poloprůhledné barvy plovoucích navigačních panelů a spodního přechodu
     * přímo z aktuálního motivu (včetně dynamických barev Material You).
     *
     * @param isDarkTheme {@code true}, pokud je aktivní tmavý motiv
     */
    private void updateFloatingNavigationSurfaceColors(boolean isDarkTheme) {
        int surfaceColor = MaterialColors.getColor(
                this,
                com.google.android.material.R.attr.colorSurface,
                android.graphics.Color.WHITE
        );
        int surfaceContainerColor = MaterialColors.getColor(
                this,
                com.google.android.material.R.attr.colorSurfaceContainer,
                surfaceColor
        );
        int onSurfaceColor = MaterialColors.getColor(
                this,
                com.google.android.material.R.attr.colorOnSurface,
                isDarkTheme ? android.graphics.Color.WHITE : android.graphics.Color.BLACK
        );

        int cardBackgroundColor = ColorUtils.setAlphaComponent(surfaceContainerColor, 0xF2);
        int cardStrokeColor = ColorUtils.setAlphaComponent(onSurfaceColor, isDarkTheme ? 0x26 : 0x1F);

        if (floatingNavCard instanceof MaterialCardView card) {
            card.setCardBackgroundColor(cardBackgroundColor);
            card.setStrokeColor(cardStrokeColor);
        }
        if (floatingLeftNavCard instanceof MaterialCardView card) {
            card.setCardBackgroundColor(cardBackgroundColor);
            card.setStrokeColor(cardStrokeColor);
        }

        View bottomScrim = findViewById(R.id.bottomScrim);
        if (bottomScrim != null) {
            int scrimEndColor = ColorUtils.setAlphaComponent(surfaceColor, isDarkTheme ? 0xA0 : 0x80);
            GradientDrawable scrimDrawable = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{android.graphics.Color.TRANSPARENT, scrimEndColor}
            );
            bottomScrim.setBackground(scrimDrawable);
        }
    }


    /**
     * Aktualizuje vnitřní odsazení horního {@code appBarLayout} a výšku {@link BlurView}
     * podle aktuálních systémových insetů.
     */
    public void updateTopBarPadding() {
        View appBarLayout = findViewById(R.id.appBarLayout);
        if (appBarLayout != null) {
            appBarLayout.setPadding(
                    getEffectiveNavBarInsetLeft(),
                    statusBarInsetTop,
                    getEffectiveNavBarInsetRight(),
                    0
            );
        }

        int toolbarHeight = getToolbarHeightPx();

        if (blurView != null) {
            int totalHeight = statusBarInsetTop + toolbarHeight;

            ViewGroup.LayoutParams lp = blurView.getLayoutParams();
            if (lp != null && lp.height != totalHeight) {
                lp.height = totalHeight;
                blurView.setLayoutParams(lp);
            }
        }
        if (appBarScrollManager != null) {
            appBarScrollManager.updateInsets(statusBarInsetTop, toolbarHeight);
        }
        updateFloatingNavCardMargins();
    }


    /**
     * Aktualizuje vnější marginy spodní a levé plovoucí navigační karty podle systémových insetů.
     */
    public void updateFloatingNavCardMargins() {
        float density = getResources().getDisplayMetrics().density;
        int baseMargin = (int) (16 * density);

        if (floatingNavCard != null) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) floatingNavCard.getLayoutParams();
            if (lp != null) {
                int targetLeft = baseMargin + getEffectiveNavBarInsetLeft();
                int targetRight = baseMargin + getEffectiveNavBarInsetRight();
                int targetBottom = baseMargin + getEffectiveNavBarInsetBottom();
                if (lp.leftMargin != targetLeft || lp.rightMargin != targetRight || lp.bottomMargin != targetBottom) {
                    lp.leftMargin = targetLeft;
                    lp.rightMargin = targetRight;
                    lp.bottomMargin = targetBottom;
                    floatingNavCard.setLayoutParams(lp);
                }
            }
        }
        if (floatingLeftNavCard != null) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) floatingLeftNavCard.getLayoutParams();
            if (lp != null) {
                int targetLeft = baseMargin + getEffectiveNavBarInsetLeft();
                int targetTop = getTopBarTotalHeight() + (int) (8 * density);
                int targetBottom = baseMargin + getEffectiveNavBarInsetBottom();
                if (lp.leftMargin != targetLeft || lp.topMargin != targetTop || lp.bottomMargin != targetBottom) {
                    lp.leftMargin = targetLeft;
                    lp.topMargin = targetTop;
                    lp.bottomMargin = targetBottom;
                    floatingLeftNavCard.setLayoutParams(lp);
                }
            }
        }
    }


    /**
     * Upozorní všechny viditelné fragmenty implementující {@link OnPaddingChangeListener},
     * že došlo ke změně systémových insetů nebo rozměrů navigačních panelů.
     */
    public void notifyPaddingChanged() {
        List<Fragment> fragments = getSupportFragmentManager().getFragments();
        for (Fragment f : fragments) {
            if (f != null && f.isVisible()) {
                if (f instanceof OnPaddingChangeListener) {
                    ((OnPaddingChangeListener) f).onPaddingChanged();
                }
            }
        }
    }


    /**
     * Upozorní všechny viditelné fragmenty implementující {@link OnTopBarOffsetChangeListener}
     * na aktuální zasunutí horního AppBaru při posunu.
     *
     * @param hiddenPx Zasunutí výšky toolbaru v pixelech
     */
    private void notifyTopBarOffsetChanged(int hiddenPx) {
        List<Fragment> fragments = getSupportFragmentManager().getFragments();
        for (Fragment f : fragments) {
            if (f != null && f.isVisible()) {
                if (f instanceof OnTopBarOffsetChangeListener) {
                    ((OnTopBarOffsetChangeListener) f).onTopBarOffsetChanged(hiddenPx);
                }
            }
        }
    }


    /**
     * Synchronizuje vybranou položku ve spodní navigaci bez vyvolání nové výměny fragmentu.
     *
     * @param itemId ID položky menu spodní navigace
     */
    private void syncBottomNavigationSelection(int itemId) {
        if (myBottomNavigationView == null) {
            return;
        }
        isSyncingBottomNav = true;
        try {
            myBottomNavigationView.setSelectedItemId(itemId);
        } finally {
            isSyncingBottomNav = false;
        }
    }


    /**
     * Provede jednotné přepnutí jedné z pěti hlavních sekcí aplikace, synchronizuje spodní lištu,
     * levý navigační panel i postranní menu a vymění fragment právě jednou.
     *
     * @param itemId        ID položky z {@code menu_main_bottom} / {@code menu_main_left}
     * @param drawerNavView Postranní navigační menu (drawer) pro označení aktivní položky
     * @param fromBottomNav {@code true}, pokud událost přišla přímo ze spodní navigace
     * @return {@code true}, pokud byla položka zpracována
     */
    private boolean selectMainNavigationItem(int itemId, @Nullable NavigationView drawerNavView, boolean fromBottomNav) {
        uncheckAllMenuItems(myNavigationView.getMenu());
        selectedItemIndex = -1;

        if (itemId == R.id.meni_dashboard) {
            if (drawerNavView != null) {
                drawerNavView.setCheckedItem(R.id.menu_dashboard);
            }
            myNavigationView.setCheckedItem(myNavigationView.getMenu().getItem(0).setChecked(true));
            if (!fromBottomNav) {
                syncBottomNavigationSelection(R.id.meni_dashboard);
            }
            selectedItemIndex = 0;
            shPMainActivity.set(ACTUAL_FRAGMENT, R.id.meni_dashboard);
            actualFragment = createDashboardFragment();
            FragmentChange.replace(MainActivity.this, actualFragment, ALPHA);
            setToolbarTitle(getResources().getString(R.string.dashboard));
            return true;
        }
        if (itemId == R.id.meni_prices) {
            if (drawerNavView != null) {
                drawerNavView.setCheckedItem(R.id.menu_price_list);
            }
            myNavigationView.setCheckedItem(myNavigationView.getMenu().getItem(1).setChecked(true));
            if (!fromBottomNav) {
                syncBottomNavigationSelection(R.id.meni_prices);
            }
            selectedItemIndex = 1;
            shPMainActivity.set(ACTUAL_FRAGMENT, R.id.meni_prices);
            actualFragment = PriceListFragment.newInstance(false, -1L);
            FragmentChange.replace(MainActivity.this, actualFragment, ALPHA);
            setToolbarTitle(getResources().getString(R.string.price_lists));
            return true;
        }
        if (itemId == R.id.meni_monthly_readings) {
            if (drawerNavView != null) {
                drawerNavView.setCheckedItem(R.id.menu_monthly_reads);
            }
            myNavigationView.setCheckedItem(myNavigationView.getMenu().getItem(2).setChecked(true));
            if (!fromBottomNav) {
                syncBottomNavigationSelection(R.id.meni_monthly_readings);
            }
            selectedItemIndex = 2;
            shPMainActivity.set(ACTUAL_FRAGMENT, R.id.meni_monthly_readings);
            actualFragment = MonthlyReadingFragment.newInstance();
            FragmentChange.replace(MainActivity.this, actualFragment, ALPHA);
            setToolbarTitle(getResources().getString(R.string.month_reads));
            return true;
        }
        if (itemId == R.id.meni_subscription_points) {
            if (drawerNavView != null) {
                drawerNavView.setCheckedItem(R.id.menu_subscription_points);
            }
            myNavigationView.setCheckedItem(myNavigationView.getMenu().getItem(3).setChecked(true));
            if (!fromBottomNav) {
                syncBottomNavigationSelection(R.id.meni_subscription_points);
            }
            selectedItemIndex = 3;
            shPMainActivity.set(ACTUAL_FRAGMENT, R.id.meni_subscription_points);
            actualFragment = SubscriptionPointFragment.newInstance();
            FragmentChange.replace(MainActivity.this, actualFragment, ALPHA);
            setToolbarTitle(getResources().getString(R.string.subscription_points));
            return true;
        }
        if (itemId == R.id.meni_invoice) {
            if (drawerNavView != null) {
                drawerNavView.setCheckedItem(R.id.menu_invoices);
            }
            myNavigationView.setCheckedItem(myNavigationView.getMenu().getItem(4).setChecked(true));
            if (!fromBottomNav) {
                syncBottomNavigationSelection(R.id.meni_invoice);
            }
            selectedItemIndex = 4;
            shPMainActivity.set(ACTUAL_FRAGMENT, -1);
            actualFragment = InvoiceListFragment.newInstance();
            FragmentChange.replace(MainActivity.this, actualFragment, ALPHA);
            setToolbarTitle(getResources().getString(R.string.invoices));
            return true;
        }
        return itemId == R.id.meni_nothing;
    }


    /**
     * Odznačí všechny položky spodní a levé navigace bez spuštění nové výměny fragmentu.
     * Nastaví se aktivní neviditelná položka {@code meni_nothing}.
     */
    private void uncheckedBottomNavigation() {
        selectedItemIndex = -1;
        syncBottomNavigationSelection(R.id.meni_nothing);
        if (myNavigationView != null) {
            uncheckAllMenuItems(myNavigationView.getMenu());
        }
    }


    /**
     * Synchronizuje označenou položku spodní lišty, levého navigačního panelu a postranního menu
     * podle aktuálně zobrazeného fragmentu v hlavním kontejneru.
     */
    private void syncNavigationSelectionForCurrentFragment() {
        Fragment currentFragment = getSupportFragmentManager().findFragmentById(R.id.fragmentContainerView);
        if (currentFragment == null) {
            return;
        }
        actualFragment = currentFragment;

        NavigationView drawerNavView = findViewById(R.id.nav_view);

        if (currentFragment instanceof SettingsFragment) {
            applyNavigationSelection(-1, R.id.meni_nothing, 0, drawerNavView);
        } else if (currentFragment instanceof PriceListCompareBoxFragment) {
            applyNavigationSelection(-1, R.id.meni_nothing, R.id.menu_compare_price_list, drawerNavView);
        } else if (currentFragment instanceof DashBoardFragment
                || currentFragment instanceof NewDashBoardFragment) {
            applyNavigationSelection(0, R.id.meni_dashboard, R.id.menu_dashboard, drawerNavView);
        } else if (currentFragment instanceof PriceListFragment
                || currentFragment instanceof PriceListDetailFragment
                || currentFragment instanceof PriceListAddFragment
                || currentFragment instanceof PriceListEditFragment
                || currentFragment instanceof DownloadPriceListFragment
                || currentFragment instanceof PdfImportSelectionFragment
                || currentFragment instanceof SupportedPriceListsFragment) {
            applyNavigationSelection(1, R.id.meni_prices, R.id.menu_price_list, drawerNavView);
        } else if (currentFragment instanceof MonthlyReadingFragment
                || currentFragment instanceof MonthlyReadingDetailFragment
                || currentFragment instanceof MonthlyReadingAddEditFragmentAbstract
                || currentFragment instanceof MonthlyReadingSettingsFragment) {
            applyNavigationSelection(2, R.id.meni_monthly_readings, R.id.menu_monthly_reads, drawerNavView);
        } else if (currentFragment instanceof SubscriptionPointFragment
                || currentFragment instanceof SubscriptionPointAddFragment
                || currentFragment instanceof SubscriptionPointEditFragment
                || currentFragment instanceof AnnualGraphFullscreenFragment) {
            applyNavigationSelection(3, R.id.meni_subscription_points, R.id.menu_subscription_points, drawerNavView);
        } else if (currentFragment instanceof InvoiceListFragment
                || currentFragment instanceof InvoiceTabFragment
                || currentFragment instanceof InvoiceFragment
                || currentFragment instanceof InvoiceDetailFragment
                || currentFragment instanceof InvoiceAddEditAbstractFragment
                || currentFragment instanceof PaymentFragment
                || currentFragment instanceof PaymentAddEditFragmentAbstract) {
            applyNavigationSelection(4, R.id.meni_invoice, R.id.menu_invoices, drawerNavView);
        } else if (currentFragment instanceof HdoFragment
                || currentFragment instanceof HdoSiteFragment
                || currentFragment instanceof HdoAddEditFragmentAbstract) {
            applyNavigationSelection(-1, R.id.meni_nothing, R.id.menu_hdo, drawerNavView);
        } else if (currentFragment instanceof BackupFragment) {
            applyNavigationSelection(-1, R.id.meni_nothing, R.id.menu_backup, drawerNavView);
        } else if (currentFragment instanceof GoogleDriveFragment) {
            applyNavigationSelection(-1, R.id.meni_nothing, R.id.menu_google_drive, drawerNavView);
        } else if (currentFragment instanceof GraphMonthFragment) {
            applyNavigationSelection(-1, R.id.meni_nothing, R.id.menu_graph_month, drawerNavView);
        } else if (currentFragment instanceof GraphColorFragment) {
            applyNavigationSelection(-1, R.id.meni_nothing, R.id.menu_graph_color, drawerNavView);
        } else if (currentFragment instanceof ImportPriceListFragment) {
            applyNavigationSelection(-1, R.id.meni_nothing, R.id.menu_import_price_list, drawerNavView);
        } else if (currentFragment instanceof ExportPriceListFragment) {
            applyNavigationSelection(-1, R.id.meni_nothing, R.id.menu_export_price_list, drawerNavView);
        } else if (currentFragment instanceof HelpFragment) {
            applyNavigationSelection(-1, R.id.meni_nothing, R.id.menu_help, drawerNavView);
        } else if (currentFragment instanceof AboutMeFragment) {
            applyNavigationSelection(-1, R.id.meni_nothing, R.id.menu_about_me, drawerNavView);
        }
    }


    /**
     * Aplikuje výběr položek v dolní liště, levém panelu a postranním menu bez výměny fragmentu.
     *
     * @param leftIndex     Index položky v levém panelu ({@code 0..4}) nebo {@code -1} pro odznačení
     * @param bottomItemId  ID položky ve spodní navigaci (nebo {@code R.id.meni_nothing})
     * @param drawerItemId  ID položky v postranním menu (nebo {@code 0} pro odznačení)
     * @param drawerNavView Instance postranního menu (drawer)
     */
    private void applyNavigationSelection(int leftIndex, int bottomItemId, int drawerItemId, @Nullable NavigationView drawerNavView) {
        selectedItemIndex = leftIndex;

        if (myBottomNavigationView != null) {
            MenuItem bottomItem = myBottomNavigationView.getMenu().findItem(bottomItemId);
            if (myBottomNavigationView.getSelectedItemId() != bottomItemId
                    || (bottomItem != null && !bottomItem.isChecked())) {
                syncBottomNavigationSelection(bottomItemId);
            }
        }

        if (myNavigationView != null) {
            uncheckAllMenuItems(myNavigationView.getMenu());
            if (leftIndex >= 0 && leftIndex < myNavigationView.getMenu().size()) {
                myNavigationView.setCheckedItem(myNavigationView.getMenu().getItem(leftIndex).setChecked(true));
            }
        }

        if (drawerNavView != null) {
            if (drawerItemId != 0) {
                drawerNavView.setCheckedItem(drawerItemId);
            } else {
                uncheckAllMenuItems(drawerNavView.getMenu());
            }
        }
    }


    /**
     * HDO tray služba je z aplikace odebraná kvůli Play Console požadavkům.
     * Pokud je v preferencích uložen starý stav, vynulujeme ho.
     */
    private void startHdoService() {
        ShPHdo shPHdo = new ShPHdo(getApplicationContext());
        if (shPHdo.get(ShPHdo.ARG_RUNNING_SERVICE, false))
            shPHdo.set(ShPHdo.ARG_RUNNING_SERVICE, false);
    }


    /**
     * Nastaví jako aktivní vybranou položku bottomNavigationView
     *
     * @param id id položky
     */
    public void onCheckedNavigationItem(int id) {
        myBottomNavigationView.setSelectedItemId(id);
    }


    /**
     * Nastaví titulek toolbaru
     *
     * @param title titulek
     */
    public void setToolbarTitle(String title) {
        shPMainActivity.set(ShPMainActivity.PRIMARY_TITLE, title);
        toolbarTitle.setText(title);
    }


    /**
     * Vrátí aktuální text titulku toolbaru.
     *
     * @return Aktuální titulek toolbaru nebo {@code null}, pokud není inicializován
     */
    @Nullable
    public CharSequence getToolbarTitle() {
        return toolbarTitle != null ? toolbarTitle.getText() : null;
    }


    /**
     * Aktualizuje toolbar pro režim výběru více položek.
     *
     * @param selectedCount         Počet vybraných položek
     * @param isMultiSelect         {@code true}, pokud je aktivní režim výběru
     * @param cancelSelectionAction Akce provedená po kliknutí na tlačítko zavření výběru v toolbaru
     */
    public void updateToolbarForSelection(int selectedCount, boolean isMultiSelect, @Nullable Runnable cancelSelectionAction) {
        selectionNavigationActive = isMultiSelect;
        selectionNavigationAction = isMultiSelect ? cancelSelectionAction : null;
        if (appBarScrollManager != null) {
            appBarScrollManager.setLockedVisible(isMultiSelect);
        }

        if (isMultiSelect) {
            toolbarTitle.setText(String.valueOf(selectedCount));
        } else {
            syncToolbarTitle();
        }

        updateAppBarNavigationIcon();
    }


    /**
     * Zobrazí text v titulku toolbaru bez přepsání uloženého titulku v preferencích.
     *
     * @param title titulek k zobrazení
     */
    private void displayToolbarTitle(String title) {
        if (toolbarTitle != null) {
            toolbarTitle.setText(title);
        }
    }


    /**
     * Ověří, zda je v hlavním kontejneru aktuálně zobrazen {@link SettingsFragment}.
     *
     * @return {@code true}, pokud je aktuálním fragmentem obrazovka nastavení
     */
    private boolean isSettingsFragmentVisible() {
        return getSupportFragmentManager().findFragmentById(R.id.fragmentContainerView) instanceof SettingsFragment;
    }


    /**
     * Synchronizuje zobrazovaný titulek toolbaru s aktuálně zobrazeným fragmentem.
     * Pro obrazovku nastavení zobrazí její titulek bez přepsání uloženého titulku předchozí obrazovky,
     * při návratu z nastavení obnoví uložený titulek předchozí obrazovky.
     */
    private void syncToolbarTitle() {
        if (toolbarTitle == null || selectionNavigationActive) {
            return;
        }
        if (isSettingsFragmentVisible()) {
            displayToolbarTitle(getResources().getString(R.string.settings_app));
        } else {
            displayToolbarTitle(shPMainActivity.get(ShPMainActivity.PRIMARY_TITLE, getResources().getString(R.string.month_reads)));
        }
    }


    /**
     * Nastaví podtitulek toolbaru
     *
     * @param subtitle podtitulek
     */
    public void setToolbarSubtitle(String subtitle) {
        shPMainActivity.set(ShPMainActivity.SECONDARY_TITLE, subtitle);
        toolbarSubtitle.setText(subtitle);
    }


    /**
     * Nastaví zobrazení při změně ne/regulované ceny
     *
     * @param showRegulPrice zobrazení regulované ceny
     */
    @Override
    public void onShowRegulPrice(boolean showRegulPrice) {
        MonthlyReadingDetailFragment monthlyReadingDetailFragment = (MonthlyReadingDetailFragment) getSupportFragmentManager().findFragmentByTag(MonthlyReadingDetailFragment.TAG);
        if (monthlyReadingDetailFragment != null) {
            monthlyReadingDetailFragment.setShowRegulPrice(showRegulPrice);
        }
    }


    /**
     * Odznačí všechny položky menu
     *
     * @param menu menu pro odznačení položek
     */
    private void uncheckAllMenuItems(Menu menu) {
        for (int i = 0; i < menu.size(); i++) {
            MenuItem item = menu.getItem(i);
            if (item.hasSubMenu()) {
                Menu subMenu = item.getSubMenu();
                for (int j = 0; j < (subMenu != null ? subMenu.size() : 0); j++) {
                    subMenu.getItem(j).setChecked(false);
                }
            } else {
                item.setChecked(false);
            }
        }
    }


    /**
     * Přepne ikonu v AppBar podle stavu backstacku a synchronizuje titulek toolbaru.
     */
    private void updateAppBarNavigationIcon() {
        if (selectionNavigationActive && selectionNavigationAction != null) {
            if (getSupportActionBar() != null) {
                getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            }

            drawerToggle.setDrawerIndicatorEnabled(false);
            toolbar.setNavigationIcon(R.drawable.ic_close_24);
            drawerToggle.setToolbarNavigationClickListener(v -> {
                if (selectionNavigationAction != null) {
                    selectionNavigationAction.run();
                }
            });
            drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED);
            drawerToggle.syncState();
            return;
        }

        boolean hasBackStack = getSupportFragmentManager().getBackStackEntryCount() > 0;
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(hasBackStack);
        }

        if (hasBackStack) {
            drawerToggle.setDrawerIndicatorEnabled(false);
            toolbar.setNavigationIcon(R.drawable.ic_arrow_back_24);
            drawerToggle.setToolbarNavigationClickListener(v -> getSupportFragmentManager().popBackStack());
        } else {
            drawerToggle.setToolbarNavigationClickListener(null);
            drawerToggle.setDrawerIndicatorEnabled(true);
        }

        drawerLayout.setDrawerLockMode(hasBackStack
                ? DrawerLayout.LOCK_MODE_LOCKED_CLOSED
                : DrawerLayout.LOCK_MODE_UNLOCKED);
        drawerToggle.syncState();
        syncToolbarTitle();
    }


    /**
     * Připraví callback změn konektivity pro centrální plánování pending uploadu.
     */
    private void setupPendingUploadScheduler() {
        connectivityManager = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        if (connectivityManager == null)
            return;

        pendingUploadNetworkCallback = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(@NonNull Network network) {
                schedulePendingBackupUploadIfNeeded();
            }

            @Override
            public void onCapabilitiesChanged(@NonNull Network network, @NonNull NetworkCapabilities networkCapabilities) {
                if (networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                    schedulePendingBackupUploadIfNeeded();
                }
            }
        };

        NetworkRequest networkRequest = new NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build();
        connectivityManager.registerNetworkCallback(networkRequest, pendingUploadNetworkCallback);
    }


    /**
     * Naplánuje čekající odesílání záloh centrálně z MainActivity.
     */
    private void schedulePendingBackupUploadIfNeeded() {
        if (!NetworkUtil.isInternetAllowedBySettings(getApplicationContext()))
            return;

        PendingBackupUploadScheduler.scheduleIfNeeded(getApplicationContext(), false);
    }
    /**
     * Zpracuje kliknutí na HDO notifikaci: nastaví odběrné místo a otevře HDO fragment.
     *
     * @param intent         Příchozí intent aktivity
     * @param navigationView Postranní navigační menu (drawer) pro označení aktivní položky
     * @return {@code true}, pokud intent obsahoval akci HDO notifikace
     */
    private boolean handleHdoNotificationIntent(@Nullable Intent intent, @Nullable NavigationView navigationView) {
        if (intent == null) {
            return false;
        }

        String argsFragment = intent.getStringExtra(HdoNotice.ARGS_FRAGMENT);
        if (!HdoNotice.NOTIFICATION_HDO_SERVICE.equals(argsFragment)) {
            return false;
        }

        long subscriptionPointId = intent.getLongExtra(HdoNotice.EXTRA_SUBSCRIPTION_POINT_ID, -1L);
        if (subscriptionPointId > 0) {
            SubscriptionPoint.setCurrentSelection(getApplicationContext(), subscriptionPointId);
        }

        intent.removeExtra(HdoNotice.ARGS_FRAGMENT);
        intent.removeExtra(HdoNotice.EXTRA_SUBSCRIPTION_POINT_ID);

        if (navigationView != null) {
            navigationView.setCheckedItem(R.id.menu_hdo);
        }
        uncheckedBottomNavigation();
        actualFragment = HdoFragment.newInstance();
        FragmentChange.replace(this, actualFragment, ALPHA);
        setToolbarTitle(getResources().getString(R.string.hdo_times));
        SubscriptionPointModel subscriptionPoint = SubscriptionPoint.load(getApplicationContext());
        setToolbarSubtitle(subscriptionPoint != null ? subscriptionPoint.getName() : "");
        return true;
    }


    /**
     * Zpracuje kliknutí na notifikaci připomenutí měsíčního odečtu.
     *
     * @param intent         Příchozí intent aktivity
     * @param navigationView Postranní navigační menu (drawer) pro označení aktivní položky
     * @return {@code true}, pokud intent obsahoval akci připomenutí měsíčního odečtu
     */
    private boolean handleMonthlyReadingReminderIntent(@Nullable Intent intent, @Nullable NavigationView navigationView) {
        if (intent == null) {
            return false;
        }

        String argsFragment = intent.getStringExtra(HdoNotice.ARGS_FRAGMENT);
        if (!MonthlyReadingReminderNotice.NOTIFICATION_FRAGMENT.equals(argsFragment)) {
            return false;
        }

        long subscriptionPointId = intent.getLongExtra(HdoNotice.EXTRA_SUBSCRIPTION_POINT_ID, -1L);
        if (subscriptionPointId > 0) {
            SubscriptionPoint.setCurrentSelection(getApplicationContext(), subscriptionPointId);
        }

        intent.removeExtra(HdoNotice.ARGS_FRAGMENT);
        intent.removeExtra(HdoNotice.EXTRA_SUBSCRIPTION_POINT_ID);

        if (navigationView != null) {
            navigationView.setCheckedItem(R.id.menu_monthly_reads);
        }
        myNavigationView.setCheckedItem(myNavigationView.getMenu().getItem(2).setChecked(true));
        syncBottomNavigationSelection(R.id.meni_monthly_readings);
        selectedItemIndex = 2;
        shPMainActivity.set(ACTUAL_FRAGMENT, R.id.meni_monthly_readings);
        actualFragment = MonthlyReadingFragment.newInstance();
        FragmentChange.replace(this, actualFragment, ALPHA);
        setToolbarTitle(getResources().getString(R.string.month_reads));
        SubscriptionPointModel subscriptionPoint = SubscriptionPoint.load(getApplicationContext());
        setToolbarSubtitle(subscriptionPoint != null ? subscriptionPoint.getName() : "");
        return true;
    }


    /**
     * Zpracuje kliknutí z domovského widgetu: ověří existenci odběrného místa widgetu,
     * nastaví jej pro cílovou obrazovku a otevře odpovídající fragment (včetně formuláře
     * nového odečtu přímo pro odběrné místo widgetu).
     *
     * @param intent         Příchozí intent aktivity
     * @param navigationView Postranní navigační menu (drawer) pro označení aktivní položky
     * @return {@code true}, pokud intent obsahoval platnou navigaci z domovského widgetu
     */
    private boolean handleWidgetNavigationIntent(@Nullable Intent intent, @Nullable NavigationView navigationView) {
        if (intent == null) {
            return false;
        }
        if ((intent.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) {
            return false;
        }
        if (!WidgetNavigationHelper.ACTION_OPEN_FROM_WIDGET.equals(intent.getAction())) {
            return false;
        }

        String destination = intent.getStringExtra(WidgetNavigationHelper.EXTRA_WIDGET_DESTINATION);
        long pointId = intent.getLongExtra(WidgetNavigationHelper.EXTRA_SUBSCRIPTION_POINT_ID, -1L);
        long pointMilins = intent.getLongExtra(WidgetNavigationHelper.EXTRA_SUBSCRIPTION_POINT_MILINS, -1L);

        intent.removeExtra(WidgetNavigationHelper.EXTRA_WIDGET_DESTINATION);
        intent.removeExtra(WidgetNavigationHelper.EXTRA_SUBSCRIPTION_POINT_ID);
        intent.removeExtra(WidgetNavigationHelper.EXTRA_SUBSCRIPTION_POINT_MILINS);
        intent.removeExtra(WidgetNavigationHelper.EXTRA_APP_WIDGET_ID);
        intent.setAction(null);

        if (destination == null || destination.isEmpty()) {
            return false;
        }

        SubscriptionPointModel verifiedPoint = WidgetPointResolver.findVerifiedPoint(
                getApplicationContext(), pointId, pointMilins);
        if (verifiedPoint == null) {
            Toast.makeText(getApplicationContext(), R.string.widget_point_missing_toast, Toast.LENGTH_LONG).show();
            return false;
        }

        SubscriptionPoint.setCurrentSelection(getApplicationContext(), verifiedPoint.getId());
        getSupportFragmentManager().popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);

        switch (destination) {
            case WidgetNavigationHelper.DEST_DASHBOARD -> {
                if (navigationView != null) {
                    navigationView.setCheckedItem(R.id.menu_dashboard);
                }
                myNavigationView.setCheckedItem(myNavigationView.getMenu().getItem(0).setChecked(true));
                syncBottomNavigationSelection(R.id.meni_dashboard);
                selectedItemIndex = 0;
                shPMainActivity.set(ACTUAL_FRAGMENT, R.id.meni_dashboard);
                actualFragment = createDashboardFragment();
                FragmentChange.replace(this, actualFragment, ALPHA);
                setToolbarTitle(getResources().getString(R.string.dashboard));
            }
            case WidgetNavigationHelper.DEST_HDO -> {
                if (navigationView != null) {
                    navigationView.setCheckedItem(R.id.menu_hdo);
                }
                uncheckedBottomNavigation();
                actualFragment = HdoFragment.newInstance();
                FragmentChange.replace(this, actualFragment, ALPHA);
                setToolbarTitle(getResources().getString(R.string.hdo_times));
            }
            case WidgetNavigationHelper.DEST_BILLING -> {
                if (navigationView != null) {
                    navigationView.setCheckedItem(R.id.menu_invoices);
                }
                myNavigationView.setCheckedItem(myNavigationView.getMenu().getItem(4).setChecked(true));
                syncBottomNavigationSelection(R.id.meni_invoice);
                selectedItemIndex = 4;
                shPMainActivity.set(ACTUAL_FRAGMENT, -1);
                actualFragment = InvoiceListFragment.newInstance();
                FragmentChange.replace(this, actualFragment, ALPHA);
                setToolbarTitle(getResources().getString(R.string.invoices));
            }
            case WidgetNavigationHelper.DEST_NEW_READING -> {
                if (navigationView != null) {
                    navigationView.setCheckedItem(R.id.menu_monthly_reads);
                }
                myNavigationView.setCheckedItem(myNavigationView.getMenu().getItem(2).setChecked(true));
                syncBottomNavigationSelection(R.id.meni_monthly_readings);
                selectedItemIndex = 2;
                shPMainActivity.set(ACTUAL_FRAGMENT, R.id.meni_monthly_readings);
                actualFragment = MonthlyReadingFragment.newInstance();
                FragmentChange.replace(this, actualFragment, ALPHA);
                setToolbarTitle(getResources().getString(R.string.month_reads));
                MonthlyReadingAddFragment addFragment = MonthlyReadingAddFragment.newInstance(
                        verifiedPoint.getTableO(),
                        verifiedPoint.getTablePLATBY()
                );
                FragmentChange.replace(this, addFragment, MOVE, true);
            }
            default -> {
                if (navigationView != null) {
                    navigationView.setCheckedItem(R.id.menu_monthly_reads);
                }
                myNavigationView.setCheckedItem(myNavigationView.getMenu().getItem(2).setChecked(true));
                syncBottomNavigationSelection(R.id.meni_monthly_readings);
                selectedItemIndex = 2;
                shPMainActivity.set(ACTUAL_FRAGMENT, R.id.meni_monthly_readings);
                actualFragment = MonthlyReadingFragment.newInstance();
                FragmentChange.replace(this, actualFragment, ALPHA);
                setToolbarTitle(getResources().getString(R.string.month_reads));
            }
        }

        setToolbarSubtitle(verifiedPoint.getName());
        updateAppBarNavigationIcon();
        return true;
    }

}
