package com.assignment.laundry.simulation;

/** One reading of the whole facility, taken once per simulated second for the charts. */
public record Sample(long tMs, int served, int inLaundry,
                     int washersBusy, int dryersBusy, int kiosksBusy,
                     int washQueue, int dryQueue, int payQueue,
                     int washFailures, int payFailures) {}
