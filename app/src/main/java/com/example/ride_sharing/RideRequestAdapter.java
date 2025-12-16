package com.example.ride_sharing;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class RideRequestAdapter extends RecyclerView.Adapter<RideRequestAdapter.ViewHolder> {
    private List<RideRequest> rideRequests;
    private OnRideAcceptListener listener;

    public interface OnRideAcceptListener {
        void onAcceptRide(RideRequest ride);
    }

    public RideRequestAdapter(List<RideRequest> rideRequests, OnRideAcceptListener listener) {
        this.rideRequests = rideRequests;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_ride_request, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        RideRequest ride = rideRequests.get(position);
        holder.tvPickupLocation.setText(String.format(Locale.US, "Pickup: %.4f, %.4f",
                ride.getPickupLat(), ride.getPickupLng()));
        holder.tvDestination.setText(String.format(Locale.US, "Destination: %.4f, %.4f",
                ride.getDestLat(), ride.getDestLng()));

        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm", Locale.getDefault());
        holder.tvTime.setText(sdf.format(new Date(ride.getTimestamp())));

        holder.btnAccept.setOnClickListener(v -> listener.onAcceptRide(ride));
    }

    @Override
    public int getItemCount() {
        return rideRequests.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvPickupLocation, tvDestination, tvTime;
        Button btnAccept;

        ViewHolder(View itemView) {
            super(itemView);
            tvPickupLocation = itemView.findViewById(R.id.tvPickupLocation);
            tvDestination = itemView.findViewById(R.id.tvDestination);
            tvTime = itemView.findViewById(R.id.tvTime);
            btnAccept = itemView.findViewById(R.id.btnAccept);
        }
    }
}