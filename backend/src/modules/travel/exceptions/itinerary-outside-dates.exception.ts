import { ConflictException } from '@nestjs/common';

export const TRIP_ITINERARY_OUTSIDE_DATES_CODE = 'TRIP_ITINERARY_OUTSIDE_DATES';

/** The new dates are too short for the trip's program. Nothing was changed; the client can ask the user and send `removeItineraryOutsideDates`. */
export class ItineraryOutsideDatesException extends ConflictException {
  constructor(itemCount: number) {
    super({
      code: TRIP_ITINERARY_OUTSIDE_DATES_CODE,
      message: `${itemCount} itinerary items do not fit the new dates. Send removeItineraryOutsideDates: true to delete them.`,
    });
  }
}
