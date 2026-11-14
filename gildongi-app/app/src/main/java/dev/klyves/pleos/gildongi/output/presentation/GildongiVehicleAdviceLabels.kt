package dev.klyves.pleos.gildongi.output.presentation

import androidx.annotation.StringRes
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.agent.contract.VehicleAdviceKind
import dev.klyves.pleos.gildongi.output.recommendation.VehicleAdviceOutput
import dev.klyves.pleos.gildongi.output.recommendation.VehicleAdvicePhase

internal val VehicleAdviceOutput.speech: Int?
    get() = proposal?.kind?.speech ?: when (phase) {
        VehicleAdvicePhase.NO_PROPOSAL -> R.string.vehicle_agent_no_proposal
        VehicleAdvicePhase.UNAVAILABLE -> R.string.vehicle_agent_unavailable
        else -> null
    }

@get:StringRes
internal val VehicleAdviceKind.title: Int
    get() = when (this) {
        VehicleAdviceKind.BRAKE_INSPECTION -> R.string.vehicle_advice_brake_inspection_title
        VehicleAdviceKind.OIL_INSPECTION -> R.string.vehicle_advice_oil_inspection_title
        VehicleAdviceKind.CLOSE_DOORS -> R.string.vehicle_advice_close_doors_title
        VehicleAdviceKind.WASHER_BEFORE_WIPING -> R.string.vehicle_advice_washer_before_wiping_title
        VehicleAdviceKind.WASHER_BEFORE_TRAVEL -> R.string.vehicle_advice_washer_before_travel_title
        VehicleAdviceKind.WASHER_BEFORE_COMMUTE ->
            R.string.vehicle_advice_washer_before_commute_title
        VehicleAdviceKind.ENERGY_ROUTE_SHORTFALL ->
            R.string.vehicle_advice_energy_route_shortfall_title
        VehicleAdviceKind.ENERGY_BEFORE_DETOUR -> R.string.vehicle_advice_energy_before_detour_title
        VehicleAdviceKind.ENERGY_BEFORE_COMMUTE ->
            R.string.vehicle_advice_energy_before_commute_title
        VehicleAdviceKind.ENERGY_BEFORE_TRAVEL -> R.string.vehicle_advice_energy_before_travel_title
        VehicleAdviceKind.REST_AFTER_ARRIVAL -> R.string.vehicle_advice_rest_after_arrival_title
        VehicleAdviceKind.REST_BEFORE_CONTINUING ->
            R.string.vehicle_advice_rest_before_continuing_title
        VehicleAdviceKind.PLAN_LONG_TRIP_BREAK -> R.string.vehicle_advice_plan_long_trip_break_title
        VehicleAdviceKind.NIGHT_REST -> R.string.vehicle_advice_night_rest_title
        VehicleAdviceKind.CLOSE_WINDOWS -> R.string.vehicle_advice_close_windows_title
        VehicleAdviceKind.COOL_CABIN -> R.string.vehicle_advice_cool_cabin_title
        VehicleAdviceKind.WARM_CABIN -> R.string.vehicle_advice_warm_cabin_title
        VehicleAdviceKind.INDOOR_BREAK -> R.string.vehicle_advice_indoor_break_title
        VehicleAdviceKind.COMMUTE_DESTINATION -> R.string.vehicle_advice_commute_destination_title
        VehicleAdviceKind.ARRIVAL_PARKING -> R.string.vehicle_advice_arrival_parking_title
        VehicleAdviceKind.OVERNIGHT_STAY -> R.string.vehicle_advice_overnight_stay_title
        VehicleAdviceKind.GROUP_BREAK -> R.string.vehicle_advice_group_break_title
    }

@get:StringRes
internal val VehicleAdviceKind.body: Int
    get() = when (this) {
        VehicleAdviceKind.BRAKE_INSPECTION -> R.string.vehicle_advice_brake_inspection_body
        VehicleAdviceKind.OIL_INSPECTION -> R.string.vehicle_advice_oil_inspection_body
        VehicleAdviceKind.CLOSE_DOORS -> R.string.vehicle_advice_close_doors_body
        VehicleAdviceKind.WASHER_BEFORE_WIPING -> R.string.vehicle_advice_washer_before_wiping_body
        VehicleAdviceKind.WASHER_BEFORE_TRAVEL -> R.string.vehicle_advice_washer_before_travel_body
        VehicleAdviceKind.WASHER_BEFORE_COMMUTE ->
            R.string.vehicle_advice_washer_before_commute_body
        VehicleAdviceKind.ENERGY_ROUTE_SHORTFALL ->
            R.string.vehicle_advice_energy_route_shortfall_body
        VehicleAdviceKind.ENERGY_BEFORE_DETOUR -> R.string.vehicle_advice_energy_before_detour_body
        VehicleAdviceKind.ENERGY_BEFORE_COMMUTE ->
            R.string.vehicle_advice_energy_before_commute_body
        VehicleAdviceKind.ENERGY_BEFORE_TRAVEL -> R.string.vehicle_advice_energy_before_travel_body
        VehicleAdviceKind.REST_AFTER_ARRIVAL -> R.string.vehicle_advice_rest_after_arrival_body
        VehicleAdviceKind.REST_BEFORE_CONTINUING ->
            R.string.vehicle_advice_rest_before_continuing_body
        VehicleAdviceKind.PLAN_LONG_TRIP_BREAK -> R.string.vehicle_advice_plan_long_trip_break_body
        VehicleAdviceKind.NIGHT_REST -> R.string.vehicle_advice_night_rest_body
        VehicleAdviceKind.CLOSE_WINDOWS -> R.string.vehicle_advice_close_windows_body
        VehicleAdviceKind.COOL_CABIN -> R.string.vehicle_advice_cool_cabin_body
        VehicleAdviceKind.WARM_CABIN -> R.string.vehicle_advice_warm_cabin_body
        VehicleAdviceKind.INDOOR_BREAK -> R.string.vehicle_advice_indoor_break_body
        VehicleAdviceKind.COMMUTE_DESTINATION -> R.string.vehicle_advice_commute_destination_body
        VehicleAdviceKind.ARRIVAL_PARKING -> R.string.vehicle_advice_arrival_parking_body
        VehicleAdviceKind.OVERNIGHT_STAY -> R.string.vehicle_advice_overnight_stay_body
        VehicleAdviceKind.GROUP_BREAK -> R.string.vehicle_advice_group_break_body
    }

@get:StringRes
internal val VehicleAdviceKind.speech: Int
    get() = when (this) {
        VehicleAdviceKind.BRAKE_INSPECTION -> R.string.vehicle_advice_brake_inspection_speech
        VehicleAdviceKind.OIL_INSPECTION -> R.string.vehicle_advice_oil_inspection_speech
        VehicleAdviceKind.CLOSE_DOORS -> R.string.vehicle_advice_close_doors_speech
        VehicleAdviceKind.WASHER_BEFORE_WIPING ->
            R.string.vehicle_advice_washer_before_wiping_speech
        VehicleAdviceKind.WASHER_BEFORE_TRAVEL ->
            R.string.vehicle_advice_washer_before_travel_speech
        VehicleAdviceKind.WASHER_BEFORE_COMMUTE ->
            R.string.vehicle_advice_washer_before_commute_speech
        VehicleAdviceKind.ENERGY_ROUTE_SHORTFALL ->
            R.string.vehicle_advice_energy_route_shortfall_speech
        VehicleAdviceKind.ENERGY_BEFORE_DETOUR ->
            R.string.vehicle_advice_energy_before_detour_speech
        VehicleAdviceKind.ENERGY_BEFORE_COMMUTE ->
            R.string.vehicle_advice_energy_before_commute_speech
        VehicleAdviceKind.ENERGY_BEFORE_TRAVEL ->
            R.string.vehicle_advice_energy_before_travel_speech
        VehicleAdviceKind.REST_AFTER_ARRIVAL -> R.string.vehicle_advice_rest_after_arrival_speech
        VehicleAdviceKind.REST_BEFORE_CONTINUING ->
            R.string.vehicle_advice_rest_before_continuing_speech
        VehicleAdviceKind.PLAN_LONG_TRIP_BREAK ->
            R.string.vehicle_advice_plan_long_trip_break_speech
        VehicleAdviceKind.NIGHT_REST -> R.string.vehicle_advice_night_rest_speech
        VehicleAdviceKind.CLOSE_WINDOWS -> R.string.vehicle_advice_close_windows_speech
        VehicleAdviceKind.COOL_CABIN -> R.string.vehicle_advice_cool_cabin_speech
        VehicleAdviceKind.WARM_CABIN -> R.string.vehicle_advice_warm_cabin_speech
        VehicleAdviceKind.INDOOR_BREAK -> R.string.vehicle_advice_indoor_break_speech
        VehicleAdviceKind.COMMUTE_DESTINATION -> R.string.vehicle_advice_commute_destination_speech
        VehicleAdviceKind.ARRIVAL_PARKING -> R.string.vehicle_advice_arrival_parking_speech
        VehicleAdviceKind.OVERNIGHT_STAY -> R.string.vehicle_advice_overnight_stay_speech
        VehicleAdviceKind.GROUP_BREAK -> R.string.vehicle_advice_group_break_speech
    }
