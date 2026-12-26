package com.example.hazeguard.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.hazeguard.R;
import com.example.hazeguard.model.HazeRecord;
import com.example.hazeguard.utils.HazeUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class HazeAdapter extends RecyclerView.Adapter<HazeAdapter.VH> {
    private final List<HazeRecord> fullList = new ArrayList<>();
    private final List<HazeRecord> shownList = new ArrayList<>();
    private final OnItemClick listener;

    public interface OnItemClick {
        void onClick(HazeRecord record);
    }

    public HazeAdapter(OnItemClick listener) {
        this.listener = listener;
    }

    public void setData(List<HazeRecord> data) {
        fullList.clear();
        shownList.clear();
        if (data != null) {
            fullList.addAll(data);
            shownList.addAll(data);
        }
        notifyDataSetChanged();
    }

    public void filter(String query) {
        shownList.clear();
        String key = (query == null) ? "" : query.toLowerCase(Locale.ROOT).trim();
        if (key.isEmpty()) {
            shownList.addAll(fullList);
        } else {
            for (HazeRecord r : fullList) {
                String loc = r.getLocationName() != null ? r.getLocationName().toLowerCase(Locale.ROOT) : "";
                String state = r.getState() != null ? r.getState().toLowerCase(Locale.ROOT) : "";
                String date = r.getDate() != null ? r.getDate().toLowerCase(Locale.ROOT) : "";
                if (loc.contains(key) || state.contains(key) || date.contains(key)) {
                    shownList.add(r);
                }
            }
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_haze, parent, false);
        return new VH(view);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        HazeRecord r = shownList.get(position);
        String loc = r.getLocationName() != null ? r.getLocationName() : "";
        String state = r.getState() != null ? r.getState() : "";
        String locText = (!loc.isEmpty() && !state.isEmpty()) ? (loc + ", " + state) : (!loc.isEmpty() ? loc : state);
        holder.tvLoc.setText(locText);
        holder.tvDate.setText(((r.getDate() != null ? r.getDate() : "") + " " + (r.getTime() != null ? r.getTime() : "")).trim());
        holder.tvApi.setText(String.valueOf(r.getApiReading()));
        String status = (r.getHazeStatus() != null && !r.getHazeStatus().isEmpty())
                ? r.getHazeStatus()
                : HazeUtils.getStatus(r.getApiReading());
        holder.tvStatus.setText(status);
        holder.tvStatus.setBackgroundColor(HazeUtils.getColor(r.getApiReading()));
        holder.itemView.setOnClickListener(v -> listener.onClick(r));
    }

    @Override
    public int getItemCount() {
        return shownList.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvLoc, tvDate, tvApi, tvStatus;
        VH(@NonNull View itemView) {
            super(itemView);
            tvLoc = itemView.findViewById(R.id.tvLoc);
            tvDate = itemView.findViewById(R.id.tvDate);
            tvApi = itemView.findViewById(R.id.tvApi);
            tvStatus = itemView.findViewById(R.id.tvStatus);
        }
    }
}