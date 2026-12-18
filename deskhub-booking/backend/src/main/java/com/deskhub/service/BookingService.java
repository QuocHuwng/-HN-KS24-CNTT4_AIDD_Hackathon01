package com.deskhub.service;

import com.deskhub.dto.CreateBookingRequest;
import com.deskhub.exception.ApiException;
import com.deskhub.model.Booking;
import com.deskhub.model.BookingStatus;
import com.deskhub.model.ExtensionLog;
import com.deskhub.model.Zone;
import com.deskhub.model.ZoneType;
import com.deskhub.repository.BookingRepository;
import com.deskhub.repository.ExtensionLogRepository;
import com.deskhub.repository.ZoneRepository;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {
  public static final int MAX_BOOKING_DAYS = 14;
  public static final int MAX_EXTRA_DAYS = 10;
  public static final int MAX_EXTENSION_COUNT = 3;
  public static final int FULL_PRICE_EXTRA_DAYS = 5;
  public static final int MAX_HELD_DAYS = 20;
  public static final int MAX_OVERSTAY_DAYS = 3;
  public static final int LOST_CARD_FEE = 200_000;
  private static final List<BookingStatus> ACTIVE_STATUSES = List.of(BookingStatus.RESERVED, BookingStatus.ACTIVE);

  private final BookingRepository bookingRepository;
  private final ZoneRepository zoneRepository;
  private final ExtensionLogRepository extensionLogRepository;
  private final String configuredToday;

  public BookingService(
      BookingRepository bookingRepository,
      ZoneRepository zoneRepository,
      ExtensionLogRepository extensionLogRepository,
      @Value("${deskhub.today:2026-12-15}") String configuredToday) {
    this.bookingRepository = bookingRepository;
    this.zoneRepository = zoneRepository;
    this.extensionLogRepository = extensionLogRepository;
    this.configuredToday = configuredToday;
  }

  public LocalDate getToday() {
    return LocalDate.parse(configuredToday);
  }

  public LocalDate parseStrictDate(String rawDate, String fieldName) {
    if (rawDate == null || !rawDate.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a valid YYYY-MM-DD date");
    }
    try {
      return LocalDate.parse(rawDate);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is not a valid calendar date");
    }
  }

  /** Number of days of a period, counting both the first and the last day. */
  public static int lengthOf(LocalDate startDate, LocalDate endDate) {
    return (int) ChronoUnit.DAYS.between(startDate, endDate) + 1;
  }

  /** Extra days 1-5 cost 100% of dailyRate; from the 6th extra day 70% of dailyRate. */
  public static int calculateExtensionFee(Zone zone, int extraDays) {
    int fullDays = Math.min(extraDays, FULL_PRICE_EXTRA_DAYS);
    int discountedDays = Math.max(0, extraDays - FULL_PRICE_EXTRA_DAYS);
    int discountedRate = (int) Math.round(zone.getDailyRate() * 0.7);
    return fullDays * zone.getDailyRate() + discountedDays * discountedRate;
  }

  public List<Zone> listZones() {
    return zoneRepository.findAllByOrderByIdAsc();
  }

  public List<Booking> listBookings(String statusFilter, String zoneTypeFilter, String keyword) {
    BookingStatus status = null;
    if (statusFilter != null && !statusFilter.isEmpty()) {
      try {
        status = BookingStatus.valueOf(statusFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid status filter");
      }
    }
    ZoneType zoneType = null;
    if (zoneTypeFilter != null && !zoneTypeFilter.isEmpty()) {
      try {
        zoneType = ZoneType.valueOf(zoneTypeFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid zoneType filter");
      }
    }
    String normalizedKeyword = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);

    List<Booking> bookings = bookingRepository.findAllByOrderByIdAsc();
    if (status != null) {
      final BookingStatus targetStatus = status;
      bookings = bookings.stream().filter(b -> b.getStatus() == targetStatus).toList();
    }
    if (zoneType != null) {
      final ZoneType targetZoneType = zoneType;
      bookings = bookings.stream().filter(b -> b.getZone().getZoneType() == targetZoneType).toList();
    }
    if (!normalizedKeyword.isEmpty()) {
      bookings = bookings.stream()
          .filter(b -> b.getCustomerName().toLowerCase(Locale.ROOT).contains(normalizedKeyword))
          .toList();
    }
    return bookings;
  }

  private Booking findBooking(Long bookingId) {
    return bookingRepository.findById(bookingId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));
  }

  public Map<String, Object> getBookingDetail(Long bookingId) {
    Booking booking = findBooking(bookingId);
    List<ExtensionLog> history = extensionLogRepository.findByBookingIdOrderByIdAsc(bookingId);
    return Map.of("booking", booking, "history", history);
  }

  public Booking checkInBooking(Long bookingId) {
    Booking booking = findBooking(bookingId);
    if (booking.getStatus() != BookingStatus.RESERVED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only RESERVED bookings can be checked in");
    }
    LocalDate today = getToday();
    if (today.isBefore(booking.getStartDate()) || today.isAfter(booking.getEndDate())) {
      throw new ApiException(HttpStatus.CONFLICT, "Check-in is only allowed during the booking period");
    }
    booking.setStatus(BookingStatus.ACTIVE);
    return bookingRepository.save(booking);
  }

  /** True when on at least one day of the period every seat of the zone is held by another booking. */
  private boolean isZoneFull(Zone zone, LocalDate start, LocalDate end, Long excludeBookingId) {
    List<Booking> holding = bookingRepository.findByZoneIdAndStatusIn(zone.getId(), ACTIVE_STATUSES);
    for (LocalDate day = start; !day.isAfter(end); day = day.plusDays(1)) {
      final LocalDate current = day;
      long used = holding.stream()
          .filter(other -> excludeBookingId == null || !other.getId().equals(excludeBookingId))
          .filter(other -> !other.getStartDate().isAfter(current) && !other.getEndDate().isBefore(current))
          .count();
      if (used >= zone.getSeatCount()) {
        return true;
      }
    }
    return false;
  }

  public Booking createBooking(CreateBookingRequest request) {
    if (request == null || request.getCustomerName() == null || request.getCustomerName().isBlank()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "customerName is required");
    }
    if (request.getZoneId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "zoneId is required");
    }
    Zone zone = zoneRepository.findById(request.getZoneId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Zone not found"));
    LocalDate startDate = parseStrictDate(request.getStartDate(), "startDate");
    LocalDate endDate = parseStrictDate(request.getEndDate(), "endDate");
    if (startDate.isBefore(getToday())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "startDate cannot be in the past");
    }
    if (endDate.isBefore(startDate)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "endDate cannot be before startDate");
    }
    int days = lengthOf(startDate, endDate);
    if (days > MAX_BOOKING_DAYS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "A booking lasts at most 14 days");
    }
    if (isZoneFull(zone, startDate, endDate, null)) {
      throw new ApiException(HttpStatus.CONFLICT, "The zone has no free seat on at least one day of this period");
    }

    Booking booking = new Booking();
    booking.setZone(zone);
    booking.setCustomerName(request.getCustomerName().trim());
    booking.setStartDate(startDate);
    booking.setEndDate(endDate);
    booking.setBookingFee(days * zone.getDailyRate());
    booking.setDeposit(zone.getDeposit());
    booking.setStatus(BookingStatus.RESERVED);
    return bookingRepository.save(booking);
  }

  /** Days already held by the same customer in other RESERVED/ACTIVE bookings. */
  private int heldDaysOfOtherBookings(Booking booking) {
    return bookingRepository.findByCustomerNameAndStatusIn(booking.getCustomerName(), ACTIVE_STATUSES).stream()
        .filter(other -> !other.getId().equals(booking.getId()))
        .mapToInt(other -> lengthOf(other.getStartDate(), other.getEndDate()))
        .sum();
  }

  @Transactional
  public Map<String, Object> extendBooking(Long bookingId, Integer extraDays) {
    if (extraDays == null || extraDays < 1 || extraDays > MAX_EXTRA_DAYS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "extraDays must be a whole number from 1 to 10");
    }
    Booking booking = findBooking(bookingId);
    if (booking.getStatus() != BookingStatus.RESERVED && booking.getStatus() != BookingStatus.ACTIVE) {
      throw new ApiException(HttpStatus.CONFLICT, "Only RESERVED or ACTIVE bookings can be extended");
    }
    LocalDate today = getToday();
    LocalDate oldEndDate = booking.getEndDate();
    if (oldEndDate.isBefore(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Booking is overdue; check it out instead of extending");
    }
    if (booking.getExtensionCount() >= MAX_EXTENSION_COUNT) {
      throw new ApiException(HttpStatus.CONFLICT, "Maximum extension limit (3) reached");
    }
    LocalDate newEndDate = oldEndDate.plusDays(extraDays);
    int totalHeldDays = heldDaysOfOtherBookings(booking) + lengthOf(booking.getStartDate(), newEndDate);
    if (totalHeldDays > MAX_HELD_DAYS) {
      throw new ApiException(HttpStatus.CONFLICT, "Customer would hold more than 20 days of bookings");
    }
    Zone zone = booking.getZone();
    if (isZoneFull(zone, oldEndDate.plusDays(1), newEndDate, bookingId)) {
      throw new ApiException(HttpStatus.CONFLICT, "The zone has no free seat on at least one added day");
    }

    int fee = calculateExtensionFee(zone, extraDays);
    booking.setEndDate(newEndDate);
    booking.setExtensionCount(booking.getExtensionCount() + 1);
    booking.setExtensionFee(booking.getExtensionFee() + fee);
    Booking saved = bookingRepository.save(booking);

    ExtensionLog log = new ExtensionLog();
    log.setBookingId(bookingId);
    log.setOldEndDate(oldEndDate);
    log.setNewEndDate(newEndDate);
    log.setExtraDays(extraDays);
    log.setFee(fee);
    log.setCreatedAt(today);
    extensionLogRepository.save(log);

    List<ExtensionLog> history = extensionLogRepository.findByBookingIdOrderByIdAsc(bookingId);
    return Map.of("booking", saved, "fee", fee, "history", history);
  }

  @Transactional
  public Booking checkoutBooking(Long bookingId, Boolean cardReturned) {
    if (cardReturned == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "cardReturned must be a boolean (true or false)");
    }
    Booking booking = findBooking(bookingId);
    if (booking.getStatus() != BookingStatus.ACTIVE) {
      throw new ApiException(HttpStatus.CONFLICT, "Only ACTIVE bookings can be checked out");
    }

    LocalDate today = getToday();
    int overdueDays = (int) Math.max(0, ChronoUnit.DAYS.between(booking.getEndDate(), today));
    int chargedOverdueDays = Math.min(MAX_OVERSTAY_DAYS, overdueDays);
    int overstayFee = chargedOverdueDays * booking.getZone().getDailyRate();
    int cardFee = cardReturned ? 0 : LOST_CARD_FEE;
    int totalCharges = overstayFee + cardFee;
    int deposit = booking.getDeposit();

    booking.setOverstayFee(overstayFee);
    booking.setCardFee(cardFee);
    booking.setRefundAmount(Math.max(0, deposit - totalCharges));
    booking.setExtraCharge(Math.max(0, totalCharges - deposit));
    booking.setStatus(BookingStatus.COMPLETED);
    booking.setCheckoutDate(today);
    return bookingRepository.save(booking);
  }

  public Map<String, Object> getMonthlyReport(String monthParam) {
    if (monthParam == null || !monthParam.matches("^\\d{4}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "month must be in YYYY-MM format");
    }
    YearMonth targetMonth;
    try {
      targetMonth = YearMonth.parse(monthParam);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "month is not a valid calendar month");
    }

    Map<ZoneType, int[]> stats = new EnumMap<>(ZoneType.class);
    for (ZoneType type : ZoneType.values()) {
      stats.put(type, new int[] {0, 0});
    }

    List<Booking> completed = bookingRepository.findAllByOrderByIdAsc().stream()
        .filter(b -> b.getStatus() == BookingStatus.COMPLETED && b.getCheckoutDate() != null)
        .filter(b -> YearMonth.from(b.getCheckoutDate()).equals(targetMonth))
        .toList();

    for (Booking b : completed) {
      int revenue = b.getBookingFee() + b.getExtensionFee() + b.getOverstayFee() + b.getCardFee();
      int[] entry = stats.get(b.getZone().getZoneType());
      entry[0] += 1;
      entry[1] += revenue;
    }

    List<Map<String, Object>> groups = new ArrayList<>();
    int totalBookings = 0;
    int totalRevenue = 0;
    for (ZoneType type : ZoneType.values()) {
      int[] entry = stats.get(type);
      totalBookings += entry[0];
      totalRevenue += entry[1];
      groups.add(Map.of(
          "zoneType", type.name(),
          "bookingCount", entry[0],
          "revenue", entry[1]));
    }

    return Map.of(
        "month", monthParam,
        "groups", groups,
        "totalBookings", totalBookings,
        "totalRevenue", totalRevenue);
  }
}
