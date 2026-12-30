package cz.xlisto.elektrodroid.modules.exportimportpricelist;


import static cz.xlisto.elektrodroid.modules.exportimportpricelist.ExportPriceListAdapter.FLAG_DIALOG_FRAGMENT_EXPORT;
import static cz.xlisto.elektrodroid.modules.exportimportpricelist.ExportPriceListAdapter.FLAG_DIALOG_FRAGMENT_EXPORT_REWRITE;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.MenuHost;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;

import cz.xlisto.elektrodroid.MainActivity;
import cz.xlisto.elektrodroid.R;
import cz.xlisto.elektrodroid.databaze.DataPriceListSource;
import cz.xlisto.elektrodroid.dialogs.YesNoDialogFragment;
import cz.xlisto.elektrodroid.models.PriceListModel;
import cz.xlisto.elektrodroid.models.PriceListSumModel;
import cz.xlisto.elektrodroid.modules.backup.RecoverData;
import cz.xlisto.elektrodroid.ownview.ViewHelper;
import cz.xlisto.elektrodroid.permission.Files;
import cz.xlisto.elektrodroid.shp.ShPBackup;
import cz.xlisto.elektrodroid.ui.FloatingNavScrollListener;
import cz.xlisto.elektrodroid.ui.OnPaddingChangeListener;
import cz.xlisto.elektrodroid.utils.JSONPriceList;


/**
 * Fragment pro export ceníků do JSON souboru.
 * Umožňuje výběr ceníku, kontrolu přepsání a uložení do zvolené složky.
 * Xlisto 12.12.2023 11:17
 */
public class ExportPriceListFragment extends Fragment implements OnPaddingChangeListener {

    private RecyclerView recyclerView;
    private PriceListSumModel pending;
    private String overwriteName, overwriteFolder;


    /**
     * @return nová instance fragmentu exportu ceníků
     */
    public static ExportPriceListFragment newInstance() {
        return new ExportPriceListFragment();
    }


    /**
     * Callback z výběru složky
     */
    private final ActivityResultLauncher<Intent> resultTree = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK) {
                    assert result.getData() != null;
                    Files.activityResult(result.getData(), requireActivity());
                }
            }
    );


    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null && savedInstanceState.containsKey("export.date")) {
            pending = new PriceListSumModel(savedInstanceState.getString("export.series"),
                    savedInstanceState.getString("export.area"), savedInstanceState.getLong("export.date"),
                    savedInstanceState.getString("export.company"), savedInstanceState.getInt("export.count"));
            overwriteName = savedInstanceState.getString("export.name");
            overwriteFolder = savedInstanceState.getString("export.folder");
        }
    }


    @Override
    public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        if (pending == null) return;
        out.putString("export.series", pending.rada());
        out.putString("export.area", pending.area());
        out.putLong("export.date", pending.datum());
        out.putString("export.company", pending.firma());
        out.putInt("export.count", pending.count());
        out.putString("export.name", overwriteName);
        out.putString("export.folder", overwriteFolder);
    }


    /**
     * Vytvoří kořenové zobrazení fragmentu.
     */
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_export_price_list, container, false);
    }


    /**
     * Připraví menu exportu a zaregistruje posluchače pro potvrzení exportu/přepsání souboru.
     */
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        MenuHost menuHost = requireActivity();
        menuHost.addMenuProvider(new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                menuInflater.inflate(R.menu.menu_export, menu);
            }


            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem item) {
                if (item.getItemId() == R.id.menu_item_select_folder) {
                    Files.openTree(false, requireActivity(), resultTree);
                    return true;
                }
                return false;
            }
        }, getViewLifecycleOwner(), Lifecycle.State.RESUMED);

        recyclerView = view.findViewById(R.id.recyclerViewExport);
        if (recyclerView != null) {
            recyclerView.addOnScrollListener(new FloatingNavScrollListener(compact -> {
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).setBottomNavCompact(compact);
                }
                return kotlin.Unit.INSTANCE;
            }));
        }

        getChildFragmentManager().setFragmentResultListener(FLAG_DIALOG_FRAGMENT_EXPORT,
                getViewLifecycleOwner(), (key, result) -> confirm(result, false));
        getChildFragmentManager().setFragmentResultListener(FLAG_DIALOG_FRAGMENT_EXPORT_REWRITE,
                getViewLifecycleOwner(), (key, result) -> confirm(result, true));
    }


    private void select(PriceListSumModel item) {
        if (getChildFragmentManager().isStateSaved()
                || getChildFragmentManager().findFragmentByTag(YesNoDialogFragment.TAG) != null)
            return;
        pending = item;
        overwriteName = overwriteFolder = null;
        YesNoDialogFragment.newInstance(getString(R.string.export_price_list_title),
                        FLAG_DIALOG_FRAGMENT_EXPORT, getResources().getQuantityString(
                                R.plurals.export_price_list_title_message, item.count(), item.rada(), item.count()))
                .showNow(getChildFragmentManager(), YesNoDialogFragment.TAG);
    }


    private void unavailable() {
        android.widget.Toast.makeText(requireContext(), "Ceník není dostupný nebo se změnil. Vyberte jej znovu.",
                android.widget.Toast.LENGTH_LONG).show();
    }


    private void confirm(Bundle result, boolean overwrite) {
        PriceListSumModel item = pending;
        pending = null;
        if (!result.getBoolean(YesNoDialogFragment.RESULT)) return;
        if (item == null || item.rada() == null || item.firma() == null || item.area() == null
                || overwrite != (overwriteName != null)) {
            unavailable();
            return;
        }

        DataPriceListSource source = new DataPriceListSource(requireContext());
        source.open();
        ArrayList<PriceListModel> rows;
        try {
            rows = source.readExportPriceList(item);
        } finally {
            source.close();
        }
        if (rows.isEmpty() || rows.size() != item.count()) {
            unavailable();
            return;
        }

        String fileName = item.firma() + " " + item.rada() + " "
                + ViewHelper.getSimpleDateFormat().format(item.datum()) + " " + item.area() + ".json";
        Uri folder = Uri.parse(new ShPBackup(requireActivity()).get(ShPBackup.FOLDER_BACKUP, RecoverData.DEF_URI));
        Files files = new Files();
        if (overwrite && (!fileName.equals(overwriteName) || !folder.toString().equals(overwriteFolder))) {
            unavailable();
            return;
        }
        if (!overwrite && files.existJSONFile(requireActivity(), fileName, folder)) {
            pending = item;
            overwriteName = fileName;
            overwriteFolder = folder.toString();
            YesNoDialogFragment.newInstance(getString(R.string.export_price_list_title),
                            FLAG_DIALOG_FRAGMENT_EXPORT_REWRITE,
                            getString(R.string.export_price_list_rewrite_file_message, fileName))
                    .show(getChildFragmentManager(), YesNoDialogFragment.TAG);
            return;
        }
        String json = new JSONPriceList().buildJSON(item, rows);
        files.saveJSONFile(requireActivity(), requireView(), json, fileName, folder, resultTree);
    }


    @Override
    public void onDestroyView() {
        recyclerView.setAdapter(null);
        recyclerView = null;
        super.onDestroyView();
    }


    /**
     * Načte souhrn ceníků a aktualizuje seznam pro export.
     */
    @Override
    public void onResume() {
        super.onResume();

        DataPriceListSource dataPriceListSource = new DataPriceListSource(getContext());
        dataPriceListSource.open();
        ArrayList<PriceListSumModel> priceListSumModels = dataPriceListSource.readSumPriceList();
        dataPriceListSource.close();

        ExportPriceListAdapter exportPriceListAdapter = new ExportPriceListAdapter(requireContext(), priceListSumModels, this::select);
        recyclerView.setHasFixedSize(true);
        recyclerView.setAdapter(exportPriceListAdapter);
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        updateRecyclerViewPadding();
    }


    public void updateRecyclerViewPadding() {
        if (!isAdded()) return;
        if (getActivity() instanceof MainActivity mainAct) {
            float density = getResources().getDisplayMetrics().density;
            int topPaddingPx = mainAct.getTopBarTotalHeight();
            int bottomPaddingPx = mainAct.isNavRail()
                    ? mainAct.getEffectiveNavBarInsetBottom() + (int) (16 * density)
                    : mainAct.getEffectiveNavBarInsetBottom() + (int) (112 * density);
            int leftPaddingPx = mainAct.getLeftNavTotalWidth();
            int rightPaddingPx = mainAct.getEffectiveNavBarInsetRight();

            if (getView() != null) {
                getView().setAlpha(1.0f);
                getView().setPadding(leftPaddingPx, 0, rightPaddingPx, 0);
            }

            if (recyclerView != null) {
                recyclerView.setClipToPadding(false);
                recyclerView.setPadding((int) (5 * density), topPaddingPx, (int) (5 * density), bottomPaddingPx);
            }
        }
    }


    @Override
    public void onPaddingChanged() {
        updateRecyclerViewPadding();
    }

}
