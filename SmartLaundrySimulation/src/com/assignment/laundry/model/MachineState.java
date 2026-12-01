package com.assignment.laundry.model;

public enum MachineState {
    AVAILABLE,   // free, can be claimed
    BUSY,        // washing / drying / processing a payment
    FAILED,      // has just broken down (washer) or rejected a payment (kiosk)
    RETRYING,    // washer is being repaired, its customer will retry on a machine
    OFFLINE,     // kiosk out of service for the day until the owner repairs it
    IDLE
}
