package cz.xlisto.elektrodroid.modules.payment;


import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.MenuHost;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;

import cz.xlisto.elektrodroid.R;
import cz.xlisto.elektrodroid.databaze.DataInvoiceSource;
import cz.xlisto.elektrodroid.databaze.DataSubscriptionPointSource;
import cz.xlisto.elektrodroid.modules.settings.SettingsFragment;
import cz.xlisto.elektrodroid.dialogs.YesNoDialogFragment;
import cz.xlisto.elektrodroid.models.PaymentModel;
import cz.xlisto.elektrodroid.models.SubscriptionPointModel;
import cz.xlisto.elektrodroid.MainActivity;
import cz.xlisto.elektrodroid.ui.OnPaddingChangeListener;
import cz.xlisto.elektrodroid.utils.FragmentChange;
import cz.xlisto.elektrodroid.utils.SubscriptionPoint;
import cz.xlisto.elektrodroid.utils.UIHelper;


/**
 * Fragment zobrazující zálohové platby
 */
public class PaymentFragment extends Fragment implements OnPaddingChangeListener {

    private static final String TAG = "PaymentFragment";
    private static final String ID_FAK = "idFak";
    private static final String POSITION = "position";
    private String table;
    private long idFak;
    private int position;
    private RecyclerView rv;
    private TextView tvTotal, tvDiscount;
    private ArrayList<PaymentModel> payments = new ArrayList<>();
    private PaymentAdapter paymentAdapter;
    private FloatingActionButton fab;
    private MenuItem addMenuItem;


    public static PaymentFragment newInstance(long idFak, int position) {
        PaymentFragment fragment = new PaymentFragment();
        Bundle args = new Bundle();
        args.putLong(ID_FAK, idFak);
        args.putInt(POSITION, position);
        fragment.setArguments(args);
        return fragment;
    }


    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SubscriptionPointModel subscriptionPoint = SubscriptionPoint.load(requireActivity());
        if (subscriptionPoint != null) {
            table = subscriptionPoint.getTablePLATBY();
        }
        if (getArguments() != null) {
            idFak = getArguments().getLong(ID_FAK);
            position = getArguments().getInt(POSITION);
        }
        if (savedInstanceState != null) {
            idFak = savedInstanceState.getLong(ID_FAK);
            position = savedInstanceState.getInt(POSITION);
        }
        loadPayments();
    }


    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        MenuHost menuHost = requireActivity();
        menuHost.addMenuProvider(new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                menuInflater.inflate(R.menu.menu_payment, menu);
                addMenuItem = menu.findItem(R.id.menu_action_add_payment);
                UIHelper.showButtons(null, fab, addMenuItem, requireActivity(), true);
            }


            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem menuItem) {
                if (menuItem.getItemId() == R.id.menu_action_add_payment) {
                    showAddPaymentDialog();
                    return true;
                }
                return false;
            }
        }, getViewLifecycleOwner(), Lifecycle.State.RESUMED);

        return inflater.inflate(R.layout.fragment_payment, container, false);
    }


    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        rv = view.findViewById(R.id.recycleViewPayment);
        tvTotal = view.findViewById(R.id.tvTotal);
        tvDiscount = view.findViewById(R.id.tvDiscountFragment);
        fab = view.findViewById(R.id.fab);
        fab.setOnClickListener(v -> showAddPaymentDialog());
        // Posluchač dialogového okna na smazání platby
        requireActivity().getSupportFragmentManager().setFragmentResultListener(PaymentAdapter.FLAG_PAYMENT_ADAPTER_DELETE, this, (requestKey, result) -> {
            if (result.getBoolean(YesNoDialogFragment.RESULT)) {
                paymentAdapter.deleteItem();
                setTotal();
            }
        });
        // Posluchač PaymentEditFragment na změnu platby
        requireActivity().getSupportFragmentManager().setFragmentResultListener(PaymentAddEditFragmentAbstract.FLAG_RESULT_PAYMENT_FRAGMENT, this,
                (requestKey, result) -> {
                    loadPayments();
                    setTotal();
                    setRecyclerView();
                });
        //Posluchač PaymentChangeInvoiceDialogFragment na změnu faktury
        requireActivity().getSupportFragmentManager().setFragmentResultListener(PaymentChangeInvoiceDialogFragment.FLAG_PAYMENT_ADAPTER_CHANGE_INVOICE, this,
                (requestKey, result) -> {
                    long selectedIdInvoiceNew = result.getLong(PaymentChangeInvoiceDialogFragment.ARG_SELECTED_ID_INVOICE);
                    long idPayment = result.getLong(PaymentChangeInvoiceDialogFragment.ARG_ID_PAYMENT);
                    long previousIdInvoice = result.getLong(PaymentChangeInvoiceDialogFragment.ARG_PREVIOUS_ID_INVOICE);
                    boolean resultChangeInvoice = result.getBoolean(PaymentChangeInvoiceDialogFragment.ARG_RESULT);
                    if (resultChangeInvoice && table != null) {
                        DataSubscriptionPointSource dataSubscriptionPointSource = new DataSubscriptionPointSource(requireActivity());
                        dataSubscriptionPointSource.open();
                        try {
                            dataSubscriptionPointSource.changeInvoicePayment(selectedIdInvoiceNew, table, idPayment);
                        } finally {
                            dataSubscriptionPointSource.close();
                        }
                    }
                    loadPayments();
                    setTotal();
                    if (selectedIdInvoiceNew != previousIdInvoice && paymentAdapter != null) {
                        //paymentAdapter.notifyItemRemoved(paymentAdapter.getSelectedPosition());
                        paymentAdapter.deleteItem();
                        PaymentAdapter.resetShowButtons();
                    }
                });
        //posluchač zavření dialogová okna nastavení
        requireActivity().getSupportFragmentManager().setFragmentResultListener(SettingsFragment.FLAG_UPDATE_SETTINGS_FOR_FRAGMENT, this,
                (requestKey, bundle) -> {
                    UIHelper.showButtons(null, fab, addMenuItem, requireActivity(), true);
                    requireActivity().invalidateOptionsMenu();
                }
        );
    }


    @Override
    public void onResume() {
        super.onResume();
        setTotal();
        setRecyclerView();
        UIHelper.showButtons(null, fab, addMenuItem, requireActivity(), true);
        updateRecyclerViewPadding();
    }


    public void updateRecyclerViewPadding() {
        if (!isAdded()) return;
        if (getActivity() instanceof MainActivity mainAct) {
            float density = getResources().getDisplayMetrics().density;
            int bottomPaddingPx = mainAct.getBottomPanelMarginPx() + (int) (8 * density);

            if (getView() != null) {
                getView().setAlpha(1.0f);
                getView().setPadding(0, 0, 0, 0);
            }

            if (tvTotal != null && tvTotal.getLayoutParams() instanceof ViewGroup.MarginLayoutParams lp) {
                if (lp.bottomMargin != bottomPaddingPx) {
                    lp.bottomMargin = bottomPaddingPx;
                    tvTotal.setLayoutParams(lp);
                }
            }

            if (rv != null) {
                rv.setClipToPadding(false);
                rv.setPadding((int) (5 * density), (int) (4 * density), (int) (5 * density), (int) (4 * density));
            }
            UIHelper.updateFabPosition(fab, getActivity());
        }
    }


    @Override
    public void onPaddingChanged() {
        updateRecyclerViewPadding();
    }


    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(ID_FAK, idFak);
        outState.putInt(POSITION, position);
    }


    @Override
    public void onPause() {
        super.onPause();
        rv.setAdapter(null);
    }


    /**
     * Načte seznam plateb a seznam faktur
     */
    private void loadPayments() {
        if (table == null) {
            payments = new ArrayList<>();
            return;
        }
        DataSubscriptionPointSource dataSubscriptionPointSource = new DataSubscriptionPointSource(requireActivity());
        dataSubscriptionPointSource.open();
        try {
            payments = dataSubscriptionPointSource.loadPayments(idFak, table);
        } finally {
            dataSubscriptionPointSource.close();
        }
    }


    /**
     * Nastaví recyclerview se seznamem plateb
     */
    private void setRecyclerView() {
        if (table == null) {
            rv.setAdapter(null);
            return;
        }
        paymentAdapter = new PaymentAdapter(payments, rv, table);
        rv.setHasFixedSize(true);
        rv.setAdapter(paymentAdapter);
        rv.setLayoutManager(new LinearLayoutManager(getContext()));
        rv.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                rv.getViewTreeObserver().removeOnPreDrawListener(this);
                for (int i = 0; i < rv.getChildCount(); i++) {
                    View v = rv.getChildAt(i);
                    Animation animation = AnimationUtils.loadAnimation(getContext(), R.anim.item_animation_fall_down);
                    v.startAnimation(animation);
                }
                return true;
            }
        });
    }


    /**
     * Nastaví formátovaný celkový součet na TextView
     */
    private void setTotal() {
        if (table == null) {
            PaymentModel.getDiscountDPHText(0.0, tvDiscount);
            tvTotal.setText(getResources().getString(R.string.sum, 0.0));
            return;
        }
        DataInvoiceSource dataInvoiceSource = new DataInvoiceSource(getContext());
        dataInvoiceSource.open();
        double discountPayment;
        double total;
        try {
            discountPayment = dataInvoiceSource.sumDiscountWithTax(idFak, table);
            total = dataInvoiceSource.sumPayment(idFak, table);
        } finally {
            dataInvoiceSource.close();
        }
        Log.w(TAG, "setTotal: " + discountPayment + " " + total);
        PaymentModel.getDiscountDPHText(discountPayment, tvDiscount);
        tvTotal.setText(getResources().getString(R.string.sum, total));
    }


    /**
     * Zobrazí dialogové okno pro přidání platby
     */
    private void showAddPaymentDialog() {
        if (table == null) {
            return;
        }
        FragmentChange.replace(requireActivity(), PaymentAddFragment.newInstance(idFak, table), FragmentChange.Transaction.MOVE, true);
    }

}