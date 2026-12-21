import { PlannerService } from '../../planner/planner.service';
import { ItineraryItemResponseDto } from '../../travel/dto/itinerary-item-response.dto';
import { TripResponseDto } from '../../travel/dto/trip-response.dto';
import { TravelService } from '../../travel/travel.service';
import { UsersService } from '../../users/users.service';
import { formatTravelContext } from '../templates/format-context.util';
import { ContextBuilder } from './context-builder.service';

function trip(id: string, startDate: string, endDate: string, status = 'PLANNED') {
  return {
    id,
    title: id,
    destination: `${id}-city`,
    country: 'Türkiye',
    startDate,
    endDate,
    status,
  } as TripResponseDto;
}

function item(tripId: string, date: string) {
  return {
    id: `${tripId}-${date}`,
    tripId,
    title: `${tripId} ${date}`,
    date,
    startTime: null,
    location: null,
    type: 'ACTIVITY',
  } as unknown as ItineraryItemResponseDto;
}

describe('ContextBuilder travel context', () => {
  const getDashboard = jest.fn();

  async function buildTravel(
    trips: { planned?: TripResponseDto[]; ongoing?: TripResponseDto[] },
    items: ItineraryItemResponseDto[] = [],
    timezone = 'Europe/Istanbul',
  ) {
    const planned = trips.planned ?? [];
    getDashboard.mockResolvedValue({
      upcomingTrips: planned,
      activeTrips: trips.ongoing ?? [],
      completedTrips: [],
      // What the stored status gives: the earliest PLANNED trip, even a past one.
      nextDestination: planned[0]?.destination ?? null,
      upcomingItineraryItems: items,
      tripCount: planned.length + (trips.ongoing ?? []).length,
    });
    const builder = new ContextBuilder(
      {
        getProfile: jest.fn().mockResolvedValue({ displayName: 'Test', language: 'tr', timezone }),
      } as unknown as UsersService,
      {} as PlannerService,
      { getDashboard } as unknown as TravelService,
    );
    const context = await builder.build('user-1', { includePlanner: false });
    return context.travel!;
  }

  const titles = (list: { title: string }[]) => list.map((entry) => entry.title);

  beforeEach(() => {
    // Only `Date` is faked. 22:30Z on the 20th is already 01:30 on the 21st in Istanbul.
    jest.useFakeTimers({ now: new Date('2026-12-20T22:30:00Z'), doNotFake: ['nextTick'] });
  });

  afterEach(() => {
    jest.useRealTimers();
  });

  it('leaves out a trip that is over, whatever status is stored', async () => {
    const travel = await buildTravel({
      planned: [trip('past', '2026-11-01', '2026-11-05'), trip('next', '2027-01-10', '2027-01-12')],
      ongoing: [trip('past-ongoing', '2026-12-01', '2026-12-04', 'ONGOING')],
    });

    expect(titles(travel.upcomingTrips)).toEqual(['next']);
    expect(travel.activeTrips).toEqual([]);
    expect(travel.nextDestination).toBe('next-city');
    expect(formatTravelContext(travel)).not.toContain('past-');
    expect(formatTravelContext(travel)).not.toContain('[PLANNED] past');
  });

  it('counts a started trip as in progress, from its first to its last day', async () => {
    const travel = await buildTravel({
      planned: [
        trip('last-day', '2026-12-18', '2026-12-21'),
        trip('middle', '2026-12-19', '2026-12-25'),
        trip('first-day', '2026-12-21', '2026-12-23'),
        trip('tomorrow', '2026-12-22', '2026-12-24'),
      ],
    });

    expect(titles(travel.activeTrips)).toEqual(['last-day', 'middle', 'first-day']);
    expect(travel.activeTrips.every((entry) => entry.status === 'ONGOING')).toBe(true);
    expect(titles(travel.upcomingTrips)).toEqual(['tomorrow']);
    expect(travel.nextDestination).toBe('tomorrow-city');
    expect(formatTravelContext(travel)).toContain(
      'Active trips (in progress today):\n- [ONGOING] last-day',
    );
  });

  it("uses the user's own day, not the UTC one", async () => {
    const trips = { planned: [trip('ends-20th', '2026-12-18', '2026-12-20')] };

    expect((await buildTravel(trips)).activeTrips).toEqual([]);
    expect(titles((await buildTravel(trips, [], 'America/New_York')).activeTrips)).toEqual([
      'ends-20th',
    ]);
  });

  it('leaves out itinerary items of past days and of trips that are over', async () => {
    const travel = await buildTravel(
      {
        planned: [
          trip('past', '2026-11-01', '2026-11-05'),
          trip('current', '2026-12-19', '2026-12-25'),
        ],
      },
      [item('current', '2026-12-20'), item('current', '2026-12-21'), item('past', '2026-12-22')],
    );

    expect(titles(travel.upcomingItineraryItems)).toEqual(['current 2026-12-21']);
  });
});
