package com.example.meal_plus_plus;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.meal_plus_plus.data.DaySummary;

import java.util.ArrayList;

//Recycler Adapter for the History screen.
//One card per saved day: date, total vs goal, and a check / cross status (also written out in words).
public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.ViewHolder> {

    //what a row tap / long press does is decided by the screen, not the adapter
    public interface Listener {
        void onOpen(DaySummary day);

        void onDelete(DaySummary day);
    }

    //Reference to data
    private final ArrayList<DaySummary> data;
    private final Listener listener;

    //constructor
    public HistoryAdapter(ArrayList<DaySummary> data, Listener listener) {
        this.data = data;
        this.listener = listener;
    }

    //inflates rows as user scrolls list
    @NonNull
    @Override
    public HistoryAdapter.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater layout = LayoutInflater.from(parent.getContext());
        View view = layout.inflate(R.layout.item_history, parent, false);
        return new HistoryAdapter.ViewHolder(view);
    }

    //sets data for the current view and registers events for the row
    @Override
    public void onBindViewHolder(@NonNull HistoryAdapter.ViewHolder holder, int position) {
        DaySummary day = data.get(position);
        Context context = holder.itemView.getContext();
        boolean over = day.isOverGoal();
        int color = ContextCompat.getColor(context, over ? R.color.over_budget : R.color.under_budget);

        holder.tvDay.setText(DateFmt.full(day.date));
        holder.tvTotals.setText(day.entryCount == 1
                ? context.getString(R.string.history_totals_one, day.total, day.goal)
                : context.getString(R.string.history_totals, day.total, day.goal, day.entryCount));
        String status = over
                ? context.getString(R.string.history_over, day.total - day.goal)
                : context.getString(R.string.history_within, day.goal - day.total);
        if (day.hasNotes) status += " · " + context.getString(R.string.history_has_notes);
        holder.tvStatus.setText(status);
        holder.tvStatus.setTextColor(color);
        holder.ivStatus.setImageResource(over ? R.drawable.ic_cancel : R.drawable.ic_check_circle);
        ImageViewCompat.setImageTintList(holder.ivStatus, ColorStateList.valueOf(color));

        //one sentence for screen readers instead of four separate pieces
        holder.itemView.setContentDescription(DateFmt.spoken(day.date) + ". " + holder.tvTotals.getText() + ". " + status);
        holder.itemView.setOnClickListener(view -> listener.onOpen(day));
        holder.itemView.setOnLongClickListener(view -> {
            listener.onDelete(day);
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return data.size();
    }

    //required class that retrieves references to the widgets in each row
    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvDay;
        TextView tvTotals;
        TextView tvStatus;
        ImageView ivStatus;

        public ViewHolder(View v) {
            super(v);
            tvDay = v.findViewById(R.id.tvDay);
            tvTotals = v.findViewById(R.id.tvTotals);
            tvStatus = v.findViewById(R.id.tvStatus);
            ivStatus = v.findViewById(R.id.ivStatus);
        }
    }
}
