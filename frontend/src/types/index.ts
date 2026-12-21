// =====================================================================
// THE B9 LOUNGE — Shared API types (mirror of backend DTOs)
// =====================================================================

export interface ApiResponse<T> {
  success: boolean;
  message: string;
  data?: T;
  errorCode?: string;
  timestamp: string;
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

export interface UserSummary {
  id: number;
  username: string;
  email: string;
  fullName: string;
  phone?: string;
  roleId: number;
  roleCode: string;
  roleName: string;
  active: boolean;
  locked: boolean;
  isActive?: boolean;
  isAccountLocked?: boolean;
  lastLoginAt?: string;
  createdAt?: string;
  mustChangePassword: boolean;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  expiresInSeconds: number;
  user: UserSummary;
  permissions: string[];
}

export interface Floor {
  id: number;
  name: string;
  description?: string;
  displayOrder: number;
  isActive: boolean;
}

export interface Section {
  id: number;
  floorId: number;
  name: string;
  sectionType: string;
  description?: string;
  displayOrder: number;
  isActive: boolean;
}

export interface FloorTable {
  id: number;
  tableNumber: string;
  name: string;
  capacity: number;
  minCapacity: number;
  floorId: number;
  sectionId?: number;
  tableType: string;
  shape: string;
  posX: number;
  posY: number;
  assignedWaiterId?: number;
  assignedWaiterName?: string;
  mergedIntoTableId?: number;
  qrOrderingEnabled: boolean;
  notes?: string;
  occupied: boolean;
  status: string;
  openOrders: { id: number; orderNumber: string; status: string; totalAmount: number; paymentStatus: string }[];
  activeSession?: { id: number; sessionRef: string; expiresAt: string; guests: number; verificationMethod: string } | null;
  todayReservations: { id: number; referenceNumber: string; customerName: string; startTime: string; endTime: string; status: string; guestCount: number }[];
}

export interface FloorPlan {
  floors: Floor[];
  sections: Section[];
  tables: FloorTable[];
  stats: { total: number; occupied: number; available: number; capacity: number };
}

export interface MenuCategory {
  id: number;
  name: string;
  slug: string;
  description?: string;
  categoryType: string;
  displayOrder: number;
  isActive: boolean;
  isAlcoholic: boolean;
  station?: string;
}

export interface MenuVariant {
  id: number;
  menuItemId: number;
  name: string;
  price: number;
  isDefault: boolean;
  isActive: boolean;
}

export interface MenuAddon {
  id: number;
  name: string;
  price: number;
  isActive: boolean;
}

export interface MenuItem {
  id: number;
  categoryId: number;
  name: string;
  description?: string;
  imageUrl?: string;
  price: number;
  taxCategoryId?: number;
  foodType: string;
  prepStation: string;
  prepTimeMinutes: number;
  isAvailable: boolean;
  isAlcoholic: boolean;
  alcoholPercent?: number;
  minAgeRequired: number;
  allergens?: string;
  isRecommended: boolean;
  isBestseller: boolean;
  isDemo?: boolean;
  sortOrder: number;
  variants?: MenuVariant[];
  addons?: { id: number; name: string; price: number }[];
  taxCategoryName?: string;
}

export interface ModifierView {
  id: number;
  addonId?: number;
  modifierName: string;
  price: number;
  quantity: number;
}

export interface OrderItemView {
  id: number;
  menuItemId: number;
  itemName: string;
  variantName?: string;
  quantity: number;
  unitPrice: number;
  addonsTotal: number;
  lineSubtotal: number;
  discountAmount: number;
  taxRatePercent: number;
  taxAmount: number;
  lineTotal: number;
  prepStation: string;
  isAlcoholic: boolean;
  specialInstructions?: string;
  status: string;
  isComplimentary: boolean;
  cancelReason?: string;
  roundNumber: number;
  preparedAt?: string;
  servedAt?: string;
  modifiers: ModifierView[];
  createdAt?: string;
}

export interface OrderView {
  id: number;
  orderNumber: string;
  orderType: string;
  tableId?: number;
  tableNumber?: string;
  tableSessionId?: number;
  customerId?: number;
  customerName?: string;
  guestCount: number;
  waiterId?: number;
  waiterName?: string;
  status: string;
  subtotal: number;
  discountTotal: number;
  taxableAmount: number;
  cgstTotal: number;
  sgstTotal: number;
  serviceCharge: number;
  roundOff: number;
  totalAmount: number;
  paymentStatus: string;
  specialInstructions?: string;
  kitchenStatus: string;
  barStatus: string;
  isComplimentary: boolean;
  cancellationReason?: string;
  placedAt: string;
  completedAt?: string;
  items: OrderItemView[];
  createdAt?: string;
  paidAmount: number;
  balanceDue: number;
}

export interface TicketItemView {
  id: number;
  orderItemId: number;
  itemName: string;
  quantity: number;
  modifiers?: string;
  specialInstructions?: string;
  status: string;
  completedAt?: string;
}

export interface KitchenTicketView {
  id: number;
  ticketNumber: string;
  orderId: number;
  orderNumber: string;
  tableNumber?: string;
  station: string;
  status: string;
  priority: string;
  notes?: string;
  startedAt?: string;
  readyAt?: string;
  completedAt?: string;
  createdAt: string;
  items: TicketItemView[];
}

export interface BarTicketView {
  id: number;
  ticketNumber: string;
  orderId: number;
  orderNumber: string;
  tableNumber?: string;
  status: string;
  priority: string;
  notes?: string;
  ageVerifiedBy?: number;
  ageVerifiedAt?: string;
  startedAt?: string;
  readyAt?: string;
  completedAt?: string;
  createdAt: string;
  items: TicketItemView[];
}

export interface Invoice {
  id: number;
  invoiceNumber: string;
  orderId: number;
  invoiceType: string;
  splitType: string;
  splitLabel?: string;
  customerId?: number;
  customerName?: string;
  customerGstin?: string;
  subtotal: number;
  discountTotal: number;
  taxableAmount: number;
  cgstTotal: number;
  sgstTotal: number;
  serviceCharge: number;
  roundOff: number;
  totalAmount: number;
  paidAmount: number;
  balanceDue: number;
  status: string;
  notes?: string;
  finalizedAt?: string;
  createdAt?: string;
  items?: InvoiceItem[];
  payments?: PaymentRecord[];
}

export interface InvoiceItem {
  id: number;
  invoiceId: number;
  orderItemId?: number;
  itemName: string;
  variantName?: string;
  quantity: number;
  unitPrice: number;
  lineSubtotal: number;
  discountAmount: number;
  taxCategoryCode?: string;
  taxRatePercent: number;
  taxAmount: number;
  lineTotal: number;
}

export interface PaymentRecord {
  id: number;
  paymentReference: string;
  invoiceId?: number;
  orderId?: number;
  amount: number;
  paymentMode: string;
  status: string;
  provider?: string;
  gatewayPaymentId?: string;
  referenceNotes?: string;
  receivedBy?: number;
  isVerified: boolean;
  verifiedAt?: string;
  paidAt: string;
  createdAt?: string;
}

export interface RefundRecord {
  id: number;
  refundReference: string;
  paymentId: number;
  invoiceId?: number;
  amount: number;
  reason: string;
  status: string;
  approvedBy?: number;
  approvedAt?: string;
  processedBy?: number;
  processedAt?: string;
  createdBy?: number;
  createdAt: string;
}

export interface Customer {
  id: number;
  customerCode: string;
  fullName: string;
  mobile: string;
  email?: string;
  dateOfBirth?: string;
  anniversaryDate?: string;
  gender?: string;
  segment: string;
  isVip: boolean;
  marketingConsent: boolean;
  consentWhatsapp: boolean;
  consentEmail: boolean;
  consentSms: boolean;
  totalVisits: number;
  totalSpend: number;
  lastVisitAt?: string;
  notes?: string;
  createdAt?: string;
}

export interface CustomerNote {
  id: number;
  customerId: number;
  noteType?: string;
  content: string;
  createdBy?: number;
  createdByName?: string;
  createdAt?: string;
}

export interface TimelineEvent {
  type: string;
  at: string;
  title: string;
  detail?: string;
  status?: string;
  referenceId?: number;
  amount?: number;
}

export interface CrmCampaign {
  id: number;
  name: string;
  channel: string;
  status: string;
  segment?: string;
  minSpend?: number;
  minVisits?: number;
  dormantDays?: number;
  vipOnly?: boolean;
  consentRequired?: boolean;
  subject?: string;
  message: string;
  scheduledAt?: string;
  sentAt?: string;
  totalRecipients?: number;
  sentCount?: number;
  failedCount?: number;
  createdBy?: number;
  createdByName?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface CampaignRecipient {
  id: number;
  campaignId: number;
  customerId: number;
  customerName?: string;
  mobile?: string;
  email?: string;
  status: string;
  provider?: string;
  rendered?: string;
  error?: string;
  createdAt?: string;
}

export interface CrmAutomation {
  id: number;
  name: string;
  triggerType: string;
  channel: string;
  template: string;
  bonusPoints?: number;
  daysBefore?: number;
  dormantDays?: number;
  status: string;
  consentRequired?: boolean;
  lastRunAt?: string;
  createdBy?: number;
  createdByName?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface CrmAutomationRun {
  id: number;
  automationId: number;
  customerId: number;
  customerName?: string;
  channel?: string;
  status: string;
  message?: string;
  pointsAwarded?: number;
  provider?: string;
  error?: string;
  runKey?: string;
  createdAt?: string;
}

export interface CrmAnalytics {
  totalCustomers: number;
  vip: number;
  repeat: number;
  dormant: number;
  atRisk: number;
  newGuests30d: number;
  totalSpend: number;
  avgSpend: number;
  avgVisits: number;
  avgRecency: number;
  avgClv: number;
  segmentDistribution: Record<string, number>;
  visitDistribution: { label: string; count: number }[];
  topCustomers: {
    id: number;
    customerCode?: string;
    fullName: string;
    segment?: string;
    totalVisits?: number;
    totalSpend?: number;
    clv?: number;
    churnRisk?: string;
  }[];
}

export interface DuplicatePair {
  reason?: string;
  matchKey?: string;
  primary: Customer;
  secondary: Customer;
  score?: number;
}

export interface Reservation {
  id: number;
  referenceNumber: string;
  customerId?: number;
  customerName: string;
  mobile: string;
  email?: string;
  reservationDate: string;
  startTime: string;
  endTime: string;
  guestCount: number;
  sectionId?: number;
  tableId?: number;
  tableNumber?: string;
  occasion?: string;
  specialRequests?: string;
  bookingNotes?: string;
  status: string;
  source: string;
  depositRequired: boolean;
  depositAmount: number;
  depositPaid: number;
  depositStatus: string;
  createdAt?: string;
}

export interface WaitlistEntry {
  id: number;
  customerName: string;
  mobile: string;
  partySize: number;
  queuedAt: string;
  estimatedWaitMinutes: number;
  status: string;
  preferredSectionId?: number;
  notes?: string;
  seatedTableId?: number;
}

export interface InventoryItem {
  id: number;
  sku: string;
  name: string;
  category: string;
  storageArea: string;
  unit: string;
  currentStock: number;
  reorderLevel: number;
  unitCost: number;
  isActive: boolean;
  notes?: string;
}

export interface StockMovement {
  id: number;
  inventoryItemId: number;
  movementType: string;
  quantity: number;
  unitCost: number;
  balanceAfter: number;
  referenceType?: string;
  referenceId?: number;
  reason?: string;
  createdAt: string;
}

export interface Supplier {
  id: number;
  supplierCode: string;
  name: string;
  contactPerson?: string;
  phone?: string;
  email?: string;
  category?: string;
  address?: string;
  gstin?: string;
  openingBalance: number;
  isActive: boolean;
  notes?: string;
  pendingPayable?: number;
}

export interface PurchaseOrder {
  id: number;
  poNumber: string;
  supplierId: number;
  supplierName?: string;
  status: string;
  orderDate: string;
  expectedDate?: string;
  subtotal: number;
  taxAmount: number;
  totalAmount: number;
  paidAmount: number;
  notes?: string;
  items?: PurchaseOrderItem[];
}

export interface PurchaseOrderItem {
  id: number;
  purchaseOrderId: number;
  inventoryItemId: number;
  itemName: string;
  quantity: number;
  unit: string;
  unitPrice: number;
  taxPercent: number;
  lineTotal: number;
  receivedQuantity: number;
}

export interface DashboardData {
  role: string;
  range: { from: string; to: string };
  kpis: Record<string, number>;
  paymentMix: { mode: string; amount: number }[];
  salesTrend: { date: string; sales: number; orders: number }[];
  bestSellers: { menuItemId: number; name: string; quantity: number; revenue: number }[];
  stationSplit: { station: string; revenue: number }[];
  operations: Record<string, number>;
  inventory: { lowStockCount: number; stockValue: number };
  customers: { total: number; vip: number };
  feedback: { total: number; openComplaints: number };
  qrSecurity: { verificationsSuccess: number; verificationsDenied: number };
  generatedAt: string;
}

export interface StaffMember {
  id: number;
  userId: number;
  fullName: string;
  username: string;
  email: string;
  roleId: number;
  isActive: boolean;
  employeeCode: string;
  designation?: string;
  department?: string;
  dateOfJoining?: string;
  monthlySalary?: number;
  isOnDuty?: boolean;
}

export interface Shift {
  id: number;
  shiftDate: string;
  shiftName: string;
  startTime: string;
  endTime: string;
  status: string;
  notes?: string;
  assignments: { id: number; userId: number; staffName: string; assignedRole: string; isCheckedIn: boolean }[];
}

export interface RestaurantSetting {
  id: number;
  settingKey: string;
  settingValue: string;
  valueType: string;
  category: string;
  description?: string;
  isPublic: boolean;
  updatedBy?: number;
}

export interface NotificationItem {
  id: number;
  notificationType: string;
  title: string;
  message: string;
  severity: string;
  targetRole?: string;
  targetUserId?: number;
  read?: boolean;
  isRead: boolean;
  createdAt: string;
}

export interface CustomerFeedback {
  id: number;
  customerId?: number;
  customerName?: string;
  tableId?: number;
  tableNumber?: string;
  orderId?: number;
  orderNumber?: string;
  overallRating: number;
  foodRating?: number;
  serviceRating?: number;
  ambienceRating?: number;
  feedbackMessage?: string;
  isComplaint: boolean;
  status: string;
  internalNotes?: string;
  createdAt: string;
}

export interface RoleRecord {
  id: number;
  code: string;
  name: string;
  description?: string;
  isSystem: boolean;
  permissions: string[];
}

export interface ReportTable {
  title: string;
  headers: string[];
  rows: string[][];
}
