package cz.xlisto.elektrodroid.modules.monthlyreading;


import static cz.xlisto.elektrodroid.utils.FragmentChange.Transaction.MOVE;

import android.annotation.SuppressLint;
import android.content.Context;

import androidx.core.text.HtmlCompat;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.fragment.app.FragmentActivity;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import cz.xlisto.elektrodroid.R;
import cz.xlisto.elektrodroid.databaze.DataMonthlyReadingSource;
import cz.xlisto.elektrodroid.databaze.DataPriceListSource;
import cz.xlisto.elektrodroid.dialogs.YesNoDialogFragment;
import cz.xlisto.elektrodroid.format.DecimalFormatHelper;
import cz.xlisto.elektrodroid.models.MonthlyReadingModel;
import cz.xlisto.elektrodroid.models.PriceListModel;
import cz.xlisto.elektrodroid.models.PriceListRegulBuilder;
import cz.xlisto.elektrodroid.models.SubscriptionPointModel;
import cz.xlisto.elektrodroid.modules.invoice.WithOutInvoiceService;
import cz.xlisto.elektrodroid.services.MonthlyReadingReminderScheduler;
import cz.xlisto.elektrodroid.ownview.ViewHelper;
import cz.xlisto.elektrodroid.shp.ShPMonthlyReading;
import cz.xlisto.elektrodroid.utils.Calculation;
import cz.xlisto.elektrodroid.utils.DetectScreenMode;
import cz.xlisto.elektrodroid.utils.DifferenceDate;
import cz.xlisto.elektrodroid.utils.FragmentChange;
import cz.xlisto.elektrodroid.utils.TextSizeAdjuster;
import cz.xlisto.elektrodroid.utils.UIHelper;


/**
 * Adaptér pro zobrazení měsíčních odečtů v {@link RecyclerView}.
 * Spravuje zobrazení položek odečtů ve třech režimech (Podrobné, Stručné, Krátké),
 * provádí výpočty spotřeby a finanční bilance a obsluhuje akce úpravy či smazání záznamu.
 */
public class MonthlyReadingAdapter extends RecyclerView.Adapter<MonthlyReadingAdapter.MyViewHolder> {

    /**
     * Tag pro logování v {@link MonthlyReadingAdapter}.
     */
    private static final String TAG = "MonthlyReadingAdapter";
    /** Klíč příznaku pro potvrzení smazání měsíčního odečtu. */
    public static final String FLAG_DELETE_MONTHLY_READING = "flagDeleteMonthlyReading";
    /**
     * Index položky s aktuálně zobrazenými tlačítky akcí (-1 značí, že žádná položka není rozbalená).
     */
    private int showButtons = -1;
    /** Seznam zobrazovaných měsíčních odečtů. */
    private final ArrayList<MonthlyReadingModel> items;
    /**
     * Příznak zobrazení zjednodušeného pohledu (zpětná
     * kompatibilita).
     */
    private final boolean simplyView;
    /**
     * Režim zobrazení měsíčních odečtů (0 = Podrobné, 1 = Stručné, 2 = Krátké).
     */
    private final int displayMode;
    /**
     * Příznak pro zohlednění regulovaných cen (zastropování v r. 2023).
     */
    private final boolean showRegulPrice;
    /** Model aktuálně vybraného odběrného místa. */
    private final SubscriptionPointModel subscriptionPoint;
    /** Kontejner {@link RecyclerView}, ve kterém jsou položky zobrazeny. */
    private final RecyclerView recyclerView;
    /** Identifikátor aktuálně vybraného měsíčního odečtu pro smazání. */
    private long selectedMonthlyReadingId;
    /** Pozice vybrané položky pro smazání v adaptéru. */
    private int selectedPosition;
    /** Posluchač událostí klepnutí na položku odečtu. */
    private OnClickItemListener onClickItemListener;
    /**
     * Mezipaměť načtených ceníků podle jejich ID, aby se při bindování neotevírala databáze opakovaně.
     */
    private final Map<Long, PriceListModel> priceListCache = new HashMap<>();


    /**
     * Držák pohledu (ViewHolder) pro položky měsíčního odečtu v {@link RecyclerView}.
     */
    public static class MyViewHolder extends RecyclerView.ViewHolder {

        RelativeLayout rootRelativeLayout, rl2, rl3;
        LinearLayout lnButtons;
        TextView tvDate, tvVt, tvNt, tvPayment, tvPriceList, tvNtDif, tvVtDif, tvVtPrice, tvNtPrice, tvPoze, tvPozePrice, tvMonth, tvDateDetail,
                tvMonthPrice, tvTotalPrice, tvDifferentPrice, tvPaymentDescription, tvNextServicesDescription, tvNextServicesPrice, tvAlertRegulPrice,
                tvVtDescription, tvNtDescription, tvDescription;
        ImageView ivIconResult, ivWarning;
        Button btnEdit, btnDetail, btnDelete;


        /**
         * Konstruktor držáku pohledu.
         *
         * @param itemView kořenové zobrazení položky
         */
        public MyViewHolder(@NonNull View itemView) {

            super(itemView);
        }

    }


    /**
     * Konstruktor adaptéru s volbou režimu zobrazení a předvybranou rozbalenou položkou.
     *
     * @param items             seznam měsíčních odečtů
     * @param subscriptionPoint model odběrného místa
     * @param displayMode       režim zobrazení (0 = Podrobné, 1 = Stručné, 2 = Krátké)
     * @param showRegulPrice    {@code true} pro zohlednění regulovaných cen
     * @param recyclerView      kontejner {@link RecyclerView}
     * @param expandedReadingId ID položky, která má zůstat rozbalená (nebo {@code -1})
     */
    public MonthlyReadingAdapter(ArrayList<MonthlyReadingModel> items, SubscriptionPointModel subscriptionPoint, int displayMode, boolean showRegulPrice, RecyclerView recyclerView, long expandedReadingId) {

        this.items = items;
        this.displayMode = displayMode;
        this.simplyView = (displayMode == ShPMonthlyReading.DISPLAY_MODE_CONDENSED || displayMode == ShPMonthlyReading.DISPLAY_MODE_MINIMAL);
        this.subscriptionPoint = subscriptionPoint;
        this.showRegulPrice = showRegulPrice;
        this.recyclerView = recyclerView;
        this.showButtons = findPositionById(expandedReadingId);
    }


    private int findPositionById(long readingId) {
        if (readingId < 0 || items == null) {
            return -1;
        }
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getId() == readingId) {
                return i;
            }
        }
        return -1;
    }


    /**
     * Vrátí pozici aktuálně rozbalené položky, nebo {@code -1}, pokud žádná položka rozbalená není.
     *
     * @return index rozbalené položky v adaptéru, nebo {@code -1}
     */
    public int getExpandedPosition() {
        return showButtons;
    }


    /**
     * Vytvoří a inicializuje objekt View z XML návrhu vzoru položky.
     * Příprava kontejneru, ve kterém budou zobrazena data jednotlivé položky.
     *
     * @param parent   ViewGroup, do kterého bude nový View přidán po jeho vytvoření.
     * @param viewType Typ nového View.
     * @return MyViewHolder obsahující nový View.
     */
    @NonNull
    @Override
    public MyViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {

        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_monthly_reading, parent, false);
        MyViewHolder vh = new MyViewHolder(v);
        vh.rootRelativeLayout = v.findViewById(R.id.rlItemMonthlyReading);
        vh.lnButtons = v.findViewById(R.id.lnButtonsMonthlyItem);
        vh.rl2 = v.findViewById(R.id.rl2);
        vh.rl3 = v.findViewById(R.id.rl3);
        vh.tvDate = v.findViewById(R.id.tvDate);
        vh.tvDateDetail = v.findViewById(R.id.tvDateDetail);
        vh.tvPriceList = v.findViewById(R.id.tvTarif);
        vh.tvVt = v.findViewById(R.id.tvVT);
        vh.tvNt = v.findViewById(R.id.tvNT);
        vh.tvVtDif = v.findViewById(R.id.tvVtRozdil);
        vh.tvNtDif = v.findViewById(R.id.tvNtRozdil);
        vh.tvVtDescription = v.findViewById(R.id.tvVTDescription);
        vh.tvNtDescription = v.findViewById(R.id.tvNTDescription);
        vh.tvPoze = v.findViewById(R.id.tvPoze);
        vh.tvPozePrice = v.findViewById(R.id.tvPozePrice);
        vh.tvPayment = v.findViewById(R.id.tvPaymentPrice);
        vh.tvPaymentDescription = v.findViewById(R.id.tvPaymentDescription);
        vh.tvVtPrice = v.findViewById(R.id.tvItemVTPrice);
        vh.tvNtPrice = v.findViewById(R.id.tvItemNTPrice);
        vh.tvMonth = v.findViewById(R.id.tvDays);
        vh.tvMonthPrice = v.findViewById(R.id.tvPriceDays);
        vh.tvTotalPrice = v.findViewById(R.id.tvTotalSum);
        vh.tvDifferentPrice = v.findViewById(R.id.tvDifferentPrice);
        vh.ivIconResult = v.findViewById(R.id.imageViewMonthlyReading);
        vh.ivWarning = v.findViewById(R.id.imageViewWarningMonthlyReading);
        vh.tvNextServicesDescription = v.findViewById(R.id.tvNextServicesDescription);
        vh.tvNextServicesPrice = v.findViewById(R.id.tvNextServicesPrice);
        vh.tvAlertRegulPrice = v.findViewById(R.id.tvAlertRegulPrice);
        vh.btnEdit = v.findViewById(R.id.btnEditMonthlyItem);
        vh.btnDetail = v.findViewById(R.id.btnDetailMonthlyItem);
        vh.btnDelete = v.findViewById(R.id.btnDeleteMonthlyItem);
        vh.tvDescription = v.findViewById(R.id.tvDescription);
        return vh;
    }


    /**
     * Nastaví data pro zobrazení v jednotlivých položkách RecyclerView.
     * Tato metoda je volána při každém zobrazení položky v RecyclerView.
     * Před vlastním plněním dat nejdříve resetuje stavy recyklovaného ViewHolderu,
     * aby se mezi položkami nepřenášela viditelnost/text z předchozího bindu.
     *
     * @param holder   ViewHolder, který bude aktualizován daty.
     * @param position Pozice položky v adapteru.
     */
    @SuppressLint("SetTextI18n")
    @Override
    public void onBindViewHolder(@NonNull MyViewHolder holder, @SuppressLint("RecyclerView") int position) {

        final MonthlyReadingModel monthlyReading = items.get(position);
        MonthlyReadingModel monthlyReadingPrevious;
        Context context = holder.rootRelativeLayout.getContext();

        PriceListModel priceList = getPriceListCached(context, monthlyReading.getPriceListId());

        if (priceList != null) {
            holder.tvPriceList.setText(priceList.getName());
        } else
            holder.tvPriceList.setText(context.getResources().getString(R.string.vyberteCenik));

        holder.tvDate.setText(ViewHelper.convertLongToDate(monthlyReading.getDate()));
        holder.tvVt.setText(DecimalFormatHelper.df2.format(monthlyReading.getVt()));
        holder.tvNt.setText(DecimalFormatHelper.df2.format(monthlyReading.getNt()));
        holder.tvPayment.setText(context.getResources().getString(R.string.float_price, monthlyReading.getPayment()));
        holder.tvAlertRegulPrice.setVisibility(View.GONE);
        resetRecycledState(holder);

        double vtDiff = 0;
        double ntDiff = 0;

        //výpočet
        if ((position + 1) < items.size()) {
            String differenceDescription = context.getResources().getString(R.string.kc_with_tax);
            vtDiff = monthlyReading.getVt() - items.get(position + 1).getVt();
            ntDiff = monthlyReading.getNt() - items.get(position + 1).getNt();
            double[] prices = new double[]{0, 0, 0, 0};
            double month;
            double monthPrice = 0;
            double total = 0;
            double different = 0;
            monthlyReadingPrevious = items.get(position + 1);
            month = Calculation.differentMonth(ViewHelper.convertLongToDate(items.get(position + 1).getDate()), holder.tvDate.getText().toString(), DifferenceDate.TypeDate.MONTH);
            if (priceList != null) {
                holder.ivWarning.setVisibility(View.INVISIBLE);
                boolean overDateRegulPrice = false;
                Calendar calendarEnd = Calendar.getInstance();
                calendarEnd.setTimeInMillis(items.get(position).getDate());
                calendarEnd.add(Calendar.DAY_OF_MONTH, -1);
                long dateStart = items.get(position + 1).getDate();
                long dateEnd = calendarEnd.getTimeInMillis();
                Calendar calendarStart = Calendar.getInstance();
                calendarStart.setTimeInMillis(dateStart);

                holder.tvDateDetail.setText(context.getResources().getString(R.string.period, ViewHelper.convertLongToDate(dateStart), ViewHelper.convertLongToDate(dateEnd)));

                if (showRegulPrice) {
                    PriceListRegulBuilder priceListRegulBuilder = new PriceListRegulBuilder(priceList, monthlyReadingPrevious);
                    priceList = priceListRegulBuilder.getRegulPriceList();

                    overDateRegulPrice = isOverDateRegulPrice(priceListRegulBuilder, monthlyReading, monthlyReadingPrevious);
                }

                boolean overDatePriceList = priceList.getValidFrom() <= dateStart && priceList.getValidTo() >= dateEnd;

                if (overDateRegulPrice || !overDatePriceList) {
                    holder.ivWarning.setVisibility(View.VISIBLE);
                    holder.tvAlertRegulPrice.setVisibility(View.VISIBLE);
                    if (!overDatePriceList) {
                        holder.tvAlertRegulPrice.setText(context.getResources().getString(R.string.alert_date_price_list));
                        holder.tvAlertRegulPrice.setTextColor(ContextCompat.getColor(holder.tvAlertRegulPrice.getContext(), R.color.color_red_alert));
                    }
                } else {
                    holder.ivWarning.setVisibility(View.INVISIBLE);
                    holder.tvAlertRegulPrice.setVisibility(View.GONE);
                }

                prices = Calculation.calculatePriceWithoutPozeKwh(priceList, subscriptionPoint);//vt, nt, stPlat, poze

                int year = calendarStart.get(Calendar.YEAR);
                if (Calculation.isZeroPozeYearForMonthlyReading(year))
                    prices[3] = 0.0;

                monthPrice = month * prices[2];
                total = monthPrice + (prices[0] * vtDiff) + (prices[1] * ntDiff) + prices[3] * (vtDiff + ntDiff) + items.get(position).getOtherServices();
                double difference = monthlyReading.getDifferenceDPH();
                if (difference > 0)
                    differenceDescription = context.getResources().getString(R.string.kc_with_discount);
                total = total + (total * priceList.getVat() / 100) - difference;
                different = monthlyReading.getPayment() - total;
            }
            String color = "red";
            holder.rootRelativeLayout.setBackground(ResourcesCompat.getDrawable(context.getResources(), R.drawable.shape_montly_reading_no, null));
            int imageResource = R.drawable.ic_ne_smile;
            if (different >= 0) {
                color = "#008000";
                holder.rootRelativeLayout.setBackground(ResourcesCompat.getDrawable(context.getResources(), R.drawable.shape_monthly_reading_yes, null));
                imageResource = R.drawable.ic_ano_smile;
            }

            holder.ivIconResult.setImageResource(imageResource);
            holder.tvVtDif.setText(context.getResources().getString(R.string.consuption, DecimalFormatHelper.df2.format(vtDiff)));
            holder.tvNtDif.setText(context.getResources().getString(R.string.consuption, DecimalFormatHelper.df2.format(ntDiff)));
            holder.tvVtPrice.setText(context.getResources().getString(R.string.string_price, DecimalFormatHelper.df2.format(prices[0] * vtDiff)));
            holder.tvNtPrice.setText(context.getResources().getString(R.string.string_price, DecimalFormatHelper.df2.format(prices[1] * ntDiff)));
            holder.tvPozePrice.setText(context.getResources().getString(R.string.string_price, DecimalFormatHelper.df2.format(prices[3] * (vtDiff + ntDiff))));
            holder.tvNextServicesPrice.setText(context.getResources().getString(R.string.string_price, DecimalFormatHelper.df2.format(items.get(position).getOtherServices())));
            holder.tvMonth.setText(HtmlCompat.fromHtml(context.getResources().getString(R.string.count_months_html, (DecimalFormatHelper.df3.format(month))), HtmlCompat.FROM_HTML_MODE_LEGACY));
            holder.tvMonthPrice.setText(context.getResources().getString(R.string.string_price, DecimalFormatHelper.df2.format(monthPrice)));
            holder.tvTotalPrice.setText(HtmlCompat.fromHtml(context.getResources().getString(R.string.total_price_html, DecimalFormatHelper.df2.format(total), differenceDescription), HtmlCompat.FROM_HTML_MODE_LEGACY));
            holder.tvDifferentPrice.setText(HtmlCompat.fromHtml(context.getResources().getString(R.string.total_different_html, color, DecimalFormatHelper.df2.format(different)), HtmlCompat.FROM_HTML_MODE_LEGACY));

            List<TextView> textViewsVt = Arrays.asList(holder.tvVtDescription, holder.tvVt, holder.tvVtDif, holder.tvVtPrice);
            List<TextView> textViewsNt = Arrays.asList(holder.tvNtDescription, holder.tvNt, holder.tvNtDif, holder.tvNtPrice);

            TextSizeAdjuster.adjustTextSize(holder.rl2, textViewsVt, context);
            TextSizeAdjuster.adjustTextSize(holder.rl2, textViewsNt, context);

        } else {
            monthlyReadingPrevious = null;
        }

        holder.rootRelativeLayout.setOnClickListener(v -> {
            int adapterPosition = holder.getBindingAdapterPosition();
            if (adapterPosition == RecyclerView.NO_POSITION) return;

            UIHelper.beginSnappyTransition(recyclerView);

            int previousExpanded = showButtons;
            if (previousExpanded >= 0 && previousExpanded != adapterPosition) {
                RecyclerView.ViewHolder viewHolder = recyclerView.findViewHolderForAdapterPosition(previousExpanded);
                if (viewHolder != null) {
                    View prevButtons = viewHolder.itemView.findViewById(R.id.lnButtonsMonthlyItem);
                    if (prevButtons != null) {
                        prevButtons.setVisibility(View.GONE);
                    }
                } else {
                    notifyItemChanged(previousExpanded);
                }
            }

            if (previousExpanded == adapterPosition) {
                showButtons = -1;
                showButtons(holder, adapterPosition);
                if (onClickItemListener != null)
                    onClickItemListener.setClickPriceListListener(-1L, -1L);
            } else {
                showButtons = adapterPosition;
                showButtons(holder, adapterPosition);
                if (onClickItemListener != null) {
                    if (monthlyReadingPrevious != null)
                        onClickItemListener.setClickPriceListListener(monthlyReading.getId(), monthlyReadingPrevious.getId());
                    else
                        onClickItemListener.setClickPriceListListener(monthlyReading.getId(), -1L);
                }
            }

        });

        holder.btnEdit.setOnClickListener(v -> {
            MonthlyReadingEditFragment monthlyReadingEditFragment = MonthlyReadingEditFragment.newInstance(
                    subscriptionPoint.getTableO(),
                    monthlyReading.getId(),
                    isFirst(position),
                    isChangeMeter(monthlyReading));
            FragmentChange.replace((FragmentActivity) context, monthlyReadingEditFragment, MOVE, true);
        });

        holder.btnDetail.setOnClickListener(v -> {
            if (monthlyReadingPrevious != null) {
                MonthlyReadingDetailFragment monthlyReadingDetailFragment = MonthlyReadingDetailFragment.newInstance(monthlyReading.getId(), monthlyReadingPrevious.getId(), showRegulPrice);
                FragmentChange.replace((FragmentActivity) context, monthlyReadingDetailFragment, MOVE, true);
            }
        });

        if (DetectScreenMode.isLandscape(context))
            holder.btnDetail.setVisibility(View.GONE);

        holder.btnDelete.setOnClickListener(v -> {
            selectedMonthlyReadingId = monthlyReading.getId();
            selectedPosition = position;
            YesNoDialogFragment yesNoDialogFragment = YesNoDialogFragment.newInstance(context.getResources().getString(R.string.smazat_mesicni_odecet), FLAG_DELETE_MONTHLY_READING);
            yesNoDialogFragment.show(((FragmentActivity) context).getSupportFragmentManager(), TAG);
        });

        if (isFirst(position) || isChangeMeter(monthlyReading)) {
            holder.tvPriceList.setVisibility(View.GONE);
            holder.tvPayment.setVisibility(View.GONE);
            holder.rl3.setVisibility(View.GONE);
            holder.tvVtPrice.setVisibility(View.GONE);
            holder.tvNtPrice.setVisibility(View.GONE);
            holder.tvVtDif.setVisibility(View.GONE);
            holder.tvNtDif.setVisibility(View.GONE);
            holder.tvMonthPrice.setVisibility(View.GONE);
            holder.ivIconResult.setVisibility(View.GONE);
            holder.tvAlertRegulPrice.setVisibility(View.GONE);
            holder.tvMonth.setText(context.getResources().getString(R.string.first_reading));
            holder.rootRelativeLayout.setBackground(ResourcesCompat.getDrawable(context.getResources(), R.drawable.shape_monthly_reading_gray, null));
            holder.tvDateDetail.setVisibility(View.GONE);
            holder.btnDetail.setVisibility(View.GONE);
            holder.ivWarning.setVisibility(View.INVISIBLE);
            if (simplyView) {
                holder.tvMonth.setVisibility(View.GONE);
            } else {
                holder.tvMonth.setVisibility(View.VISIBLE);
            }

        } else {

            //poslední položka v seznamu
            holder.tvPriceList.setVisibility(View.VISIBLE);
            holder.tvPayment.setVisibility(View.VISIBLE);
            holder.rl3.setVisibility(View.VISIBLE);
            holder.tvVtPrice.setVisibility(View.VISIBLE);
            holder.tvVtDif.setVisibility(View.VISIBLE);
            holder.tvMonthPrice.setVisibility(View.VISIBLE);
            holder.ivIconResult.setVisibility(View.VISIBLE);
            if (priceList != null) {
                //skrytí NT sazby u jednotarifních sazeb
                if (priceList.getPriceNT() == 0 && priceList.getDistNT() == 0) {
                    holder.tvNtDescription.setVisibility(View.GONE);
                    holder.tvNt.setVisibility(View.GONE);
                    holder.tvNtDif.setVisibility(View.GONE);
                    holder.tvNtPrice.setVisibility(View.GONE);
                } else {
                    holder.tvNtDescription.setVisibility(View.VISIBLE);
                    holder.tvNt.setVisibility(View.VISIBLE);
                    holder.tvNtDif.setVisibility(View.VISIBLE);
                    holder.tvNtPrice.setVisibility(View.VISIBLE);
                }
            }
            if (displayMode == ShPMonthlyReading.DISPLAY_MODE_MINIMAL) {
                holder.tvMonthPrice.setVisibility(View.GONE);
                holder.rl2.setVisibility(View.GONE);
                holder.tvPayment.setVisibility(View.GONE);
                holder.tvPaymentDescription.setVisibility(View.GONE);
                holder.ivIconResult.setVisibility(View.GONE);
                holder.tvPriceList.setVisibility(View.GONE);
                holder.tvPoze.setVisibility(View.GONE);
                holder.tvPozePrice.setVisibility(View.GONE);
                holder.tvNextServicesDescription.setVisibility(View.GONE);
                holder.tvNextServicesPrice.setVisibility(View.GONE);
                holder.tvDescription.setVisibility(View.GONE);

                double totalConsumption = vtDiff + ntDiff;
                holder.tvMonth.setText(context.getString(R.string.consuption, DecimalFormatHelper.df2.format(totalConsumption)));
            } else if (simplyView || displayMode == ShPMonthlyReading.DISPLAY_MODE_CONDENSED) {
                holder.tvPayment.setVisibility(View.GONE);
                holder.tvPaymentDescription.setVisibility(View.GONE);
                holder.ivIconResult.setVisibility(View.GONE);
                holder.tvPriceList.setVisibility(View.GONE);

                RelativeLayout.LayoutParams paramsTvMonthPrice = (RelativeLayout.LayoutParams) holder.tvMonthPrice.getLayoutParams();
                paramsTvMonthPrice.removeRule(RelativeLayout.START_OF);
                paramsTvMonthPrice.addRule(RelativeLayout.ALIGN_PARENT_END, R.id.tvDays);
                holder.tvMonthPrice.setLayoutParams(paramsTvMonthPrice);

            } else {
                holder.tvPayment.setVisibility(View.VISIBLE);
                holder.tvPaymentDescription.setVisibility(View.VISIBLE);
                holder.ivIconResult.setVisibility(View.VISIBLE);
                holder.tvPriceList.setVisibility(View.VISIBLE);

                RelativeLayout.LayoutParams paramsTvMonthPrice = (RelativeLayout.LayoutParams) holder.tvMonthPrice.getLayoutParams();
                paramsTvMonthPrice.addRule(RelativeLayout.START_OF, R.id.imageViewMonthlyReading);
                paramsTvMonthPrice.removeRule(RelativeLayout.ALIGN_PARENT_END);
                holder.tvMonthPrice.setLayoutParams(paramsTvMonthPrice);
            }

            if (displayMode != ShPMonthlyReading.DISPLAY_MODE_MINIMAL) {
                if (items.get(position).getOtherServices() > 0) {
                    holder.tvNextServicesDescription.setVisibility(View.VISIBLE);
                    holder.tvNextServicesPrice.setVisibility(View.VISIBLE);
                } else {
                    holder.tvNextServicesDescription.setVisibility(View.GONE);
                    holder.tvNextServicesPrice.setVisibility(View.GONE);
                }

                if (monthlyReading.getDescription() != null) {
                    if (monthlyReading.getDescription().isEmpty()) {
                        holder.tvDescription.setVisibility(View.GONE);
                    } else {
                        holder.tvDescription.setVisibility(View.VISIBLE);
                        holder.tvDescription.setText(monthlyReading.getDescription());
                    }
                } else {
                    holder.tvDescription.setVisibility(View.GONE);
                    holder.tvDescription.setText("");
                }
            }

        }

        showButtons(holder, position);
    }


    /**
     * Vrátí model ceníku z mezipaměti adaptéru, případně jej jednorázově načte z databáze.
     *
     * @param context     kontext aplikace
     * @param priceListId identifikátor ceníku
     * @return model ceníku, nebo {@code null}, pokud neexistuje
     */
    private PriceListModel getPriceListCached(@NonNull Context context, long priceListId) {
        if (priceListId <= 0) return null;
        if (priceListCache.containsKey(priceListId)) {
            return priceListCache.get(priceListId);
        }
        DataPriceListSource dataPriceListSource = new DataPriceListSource(context);
        dataPriceListSource.open();
        PriceListModel priceList;
        try {
            priceList = dataPriceListSource.readPrice(priceListId);
        } finally {
            dataPriceListSource.close();
        }
        priceListCache.put(priceListId, priceList);
        return priceList;
    }


    /**
     * Vrátí počet položek v adapteru.
     *
     * @return Počet položek v seznamu.
     */
    @Override
    public int getItemCount() {

        if (items == null) return 0;
        return items.size();
    }


    /**
     * Vrátí ID položky na zadané pozici.
     *
     * @param position Pozice položky v adapteru.
     * @return ID položky na zadané pozici.
     */
    @Override
    public long getItemId(int position) {

        long itemId = -1L;
        try {
            itemId = items.get(position).getId();
        } catch (Exception e) {
            Log.e(TAG, "getItemId: " + e.getMessage());
        }

        return itemId;
    }


    /**
     * Zkontroluje období, zda-li neobsahuje současně regulovanou a neregulovanou cenu.
     *
     * @param priceListRegulBuilder  Objekt PriceListRegulBuilder obsahující informace o regulovaných cenách.
     * @param monthlyReading         Aktuální měsíční odečet.
     * @param monthlyReadingPrevious Předchozí měsíční odečet.
     * @return boolean true - obsahuje, false - neobsahuje.
     */
    private boolean isOverDateRegulPrice(PriceListRegulBuilder priceListRegulBuilder, MonthlyReadingModel monthlyReading, MonthlyReadingModel monthlyReadingPrevious) {

        long startRegulPrice = priceListRegulBuilder.getDateStart();
        long endRegulPrice = priceListRegulBuilder.getDateEnd();
        long dateStartMonthlyReading = monthlyReadingPrevious.getDate();
        long dateEndMonthlyReading = monthlyReading.getDate() - (24 * 60 * 60 * 1000);
        //Začátek regulace musí být větší  než začátek odečtu a zároveň začátek regulace menší nebo roven než konec odečtu
        //nebo
        //Konec regulace musí být větší či rovno než začátek měsíčního odečtu a zároveň konec regulace musí být menší než konce měsíčního odečtu
        return ((startRegulPrice > dateStartMonthlyReading) && (startRegulPrice <= dateEndMonthlyReading))
                || ((endRegulPrice >= dateStartMonthlyReading) && (endRegulPrice < dateEndMonthlyReading));
    }


    /**
     * Skryje nebo zobrazí tlačítka pro smazání a editaci na základě aktuální pozice.
     *
     * @param holder   MyViewHolder, který obsahuje odkazy na zobrazené prvky v jednotlivých položkách měsíčních odečtů.
     * @param position Pozice položky v adapteru.
     */
    private void showButtons(MyViewHolder holder, int position) {

        if (showButtons == position)
            holder.lnButtons.setVisibility(View.VISIBLE);
        else
            holder.lnButtons.setVisibility(View.GONE);
    }


    /**
     * Vynuluje proměnlivé UI stavy držáku položky před novým bindem.
     * <p>
     * RecyclerView recykluje view držáky mezi různými typy položek (např. první odečet,
     * zjednodušený režim, položka s popisem). Bez tohoto resetu může dojít k překryvu textů
     * nebo k zachování viditelnosti prvků z předchozí položky.
     *
     * @param holder view holder, jehož proměnlivé stavy se resetují
     */
    private void resetRecycledState(@NonNull MyViewHolder holder) {
        holder.tvMonthPrice.setVisibility(View.VISIBLE);
        holder.rl2.setVisibility(View.VISIBLE);
        holder.rl3.setVisibility(View.VISIBLE);
        if (holder.tvPoze != null) holder.tvPoze.setVisibility(View.VISIBLE);
        holder.tvPozePrice.setVisibility(View.VISIBLE);
        holder.tvMonth.setVisibility(View.VISIBLE);
        holder.tvDateDetail.setVisibility(View.VISIBLE);
        holder.btnDetail.setVisibility(View.VISIBLE);
        holder.tvDescription.setVisibility(View.GONE);
        holder.tvDescription.setText("");
        holder.ivWarning.setVisibility(View.INVISIBLE);
    }


    /**
     * Smaže záznam měsíčního odečtu.
     *
     * @param context Kontext aplikace.
     */
    public void deleteMonthlyReading(Context context) {

        deleteMonthlyReading(selectedMonthlyReadingId, selectedPosition, context);
    }


    /**
     * Smaže záznam měsíčního odečtu.
     *
     * @param itemId   ID záznamu, který má být smazán.
     * @param position Pozice záznamu v adapteru.
     * @param context  Kontext aplikace.
     */
    private void deleteMonthlyReading(long itemId, int position, Context context) {
        if (items == null || items.isEmpty()) {
            Log.e(TAG, "deleteMonthlyReading: Pokus o odstranění z prázdného seznamu");
            return;
        }

        DataMonthlyReadingSource dataMonthlyReadingSource = new DataMonthlyReadingSource(context);
        dataMonthlyReadingSource.open();
        dataMonthlyReadingSource.deleteMonthlyReading(itemId, subscriptionPoint.getTableO());
        dataMonthlyReadingSource.close();

        // odebere položku z adapter a přepočítá pozice, vynuluje showButtons jež ukazuje na rozbalenou položku
        showButtons = -1;
        items.remove(position);
        notifyItemRemoved(position);
        notifyItemRangeChanged(Math.max(position - 1, 0), getItemCount());

        /*
        / Smaže záznam v období bez faktury pokud je vázaný k prvnímu odečtu nebo výměně elektroměru
        / WithOutInvoiceService.deleteItemInInvoiceByIdMonthlyReading(context, subscriptionPoint.getTableTED(), itemId);
        / upraví poslední záznam bez faktury podle posledního měsíčního záznamu
        */
        if (items.isEmpty()) {
            WithOutInvoiceService.deleteAllItemsInvoiceTableTED(context);
        } else {
            WithOutInvoiceService.updateAllItemsInvoice(context, subscriptionPoint.getTableTED(), subscriptionPoint.getTableFAK(), subscriptionPoint.getTableO());
        }
        MonthlyReadingReminderScheduler.rescheduleCurrentAsync(context);
    }


    /**
     * Zkontroluje, zda je měsíční odečet první.
     *
     * @param position Pozice aktuálního měsíčního odečtu v seznamu.
     * @return boolean true, pokud je měsíční odečet první nebo poslední, jinak false.
     */
    private boolean isFirst(int position) {
        return (position == items.size() - 1);
    }


    /**
     * Zkontroluje, zda je měsíční odečet veden jako výměna elektroměru.
     *
     * @param monthlyReading Aktuální měsíční odečet.
     * @return boolean true, pokud je měsíční odečet první nebo poslední, jinak false.
     */
    private boolean isChangeMeter(MonthlyReadingModel monthlyReading) {
        return monthlyReading.isChangeMeter();
    }


    /**
     * Nastaví listener pro kliknutí na položku.
     *
     * @param onClickItemListener OnClickItemListener, který bude nastaven.
     */
    public void setOnClickItemListener(OnClickItemListener onClickItemListener) {

        this.onClickItemListener = onClickItemListener;
    }


    /**
     * Vrátí aktuálně zobrazený seznam měsíčních odečtů.
     *
     * @return seznam objektů {@link MonthlyReadingModel}
     */
    public ArrayList<MonthlyReadingModel> getItems() {
        return items;
    }


    /**
     * Rozhraní pro listener kliknutí na položku.
     * Obsahuje metodu pro nastavení listeneru pro kliknutí na cenový seznam.
     */
    public interface OnClickItemListener {

        /**
         * Nastaví listener pro kliknutí na cenový seznam.
         *
         * @param idCurrentlyReading ID aktuálního odečtu.
         * @param idPreviousReading  ID předchozího odečtu.
         */
        void setClickPriceListListener(long idCurrentlyReading, long idPreviousReading);

    }

}