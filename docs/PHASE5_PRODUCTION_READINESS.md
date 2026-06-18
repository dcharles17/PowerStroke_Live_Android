# Phase 5: Production Readiness Plan

## Overview

This phase focuses on making Powerstroke Live production-ready without requiring hardware testing. These improvements will prepare the app for beta testing and eventual Play Store release.

## 🎯 Production Readiness Tasks

### 1. Settings Persistence with DataStore ⚙️

**Status:** Pending
**Priority:** High
**Estimated Effort:** 2-3 hours

**Why:** Currently the unit system toggle and other settings don't persist between app sessions. Users expect their preferences to be saved.

**Implementation Plan:**
- [ ] Add DataStore dependencies to shared module
- [ ] Create Proto DataStore schema for app preferences
- [ ] Define `AppPreferences` protobuf message
- [ ] Create `PreferencesRepository` for read/write operations
- [ ] Implement preferences in shared module for cross-module access
- [ ] Integrate with SettingsScreen to save unit system
- [ ] Integrate with MainActivity to restore preferences on launch
- [ ] Add migration logic for future schema changes

**Preferences to Store:**
- Unit system (Imperial/Metric)
- Last connected device address (for auto-reconnect)
- Selected sensors for dashboard (future)
- Custom alert thresholds (future Pro feature)
- User preferences (haptic feedback, etc.)

**Benefits:**
- Settings persist across app restarts
- Better user experience
- Foundation for Pro tier features
- Cross-module configuration sync

---

### 2. ✅ Session Reset Functionality ♻️

**Status:** Complete
**Priority:** Medium
**Estimated Effort:** 1 hour (Completed)

**Why:** Users need to clear session statistics when starting a new trip or after maintenance.

**Implementation Plan:**
- [x] Reset button exists in SensorDetailScreen
- [x] Added confirmation dialog before reset
- [x] Added global reset option in Settings
- [x] Confirmation dialogs prevent accidental resets
- [x] Reset works across all sensors via SensorStore

**What Was Built:**
- **SensorDetailScreen**: Added AlertDialog confirmation before resetting stats
- **SettingsScreen**: Added "Session Data" card with global reset button
- **MainActivity**: Wired up reset callback to SensorStore.resetStats()
- Both dialogs styled with error color scheme to indicate destructive action

**Benefits:**
- ✅ Clean session data for new trips
- ✅ Better trip tracking
- ✅ User control over data
- ✅ Safety from accidental resets

---

### 3. ✅ Build Configuration & Version Management 🏗️

**Status:** Complete
**Priority:** High
**Estimated Effort:** 2-3 hours (Completed)

**Why:** Production apps need proper versioning, feature flags, and release configurations.

**Implementation Plan:**
- [ ] Set up semantic versioning (versionName, versionCode)
- [ ] Create BuildConfig fields for feature flags
- [ ] Add build variants (debug, release, beta)
- [ ] Configure ProGuard rules for code obfuscation
- [ ] Set up release signing configuration template
- [ ] Add version display in Settings screen
- [ ] Create changelog system

**BuildConfig Fields to Add:**
- `IS_PRO_VERSION` - Feature gating
- `ENABLE_DEBUG_LOGGING` - Debug mode
- `API_ENDPOINT` - For future cloud features
- `BUILD_TIMESTAMP` - Build tracking

**ProGuard Rules Needed:**
- Keep BLE classes (BluetoothGatt, etc.)
- Keep Proto DataStore models
- Keep Car App Library classes
- Keep Compose runtime classes
- Obfuscate business logic

**Benefits:**
- Professional release management
- App security through obfuscation
- Feature flag system for A/B testing
- Easier debugging and support

---

### 4. ✅ App Icon & Branding Assets 🎨

**Status:** Planning Complete (Assets Need Creation)
**Priority:** High (Required for Release)
**Estimated Effort:** 2-4 hours

**Why:** Professional app icon is required for Play Store submission and builds brand identity.

**What Was Created:**
- **ICON_BRANDING_GUIDE.md** - Comprehensive 500+ line guide covering all icon requirements
- **ICON_CHECKLIST.md** - Quick reference checklist for implementation
- Documented all required sizes and formats
- Provided design concepts and brand guidelines
- Listed tools and resources

**Required Actions (Manual):**
- [ ] Design 1024x1024 master icon (gauge/engine concept)
- [ ] Generate mobile launcher icons (all densities)
- [ ] Generate Android Auto high-contrast icon
- [ ] Create notification icon (white silhouette)
- [ ] Create Play Store feature graphic (1024x500)
- [ ] Capture app screenshots (phone + Android Auto)

**Recommended Tools:**
- Android Studio Image Asset Studio (built-in)
- https://appicon.co/ (online generator)
- Figma/Sketch for custom design

**Brand Colors Defined:**
- Primary Blue: `#1565C0`
- Accent Orange: `#FF9800`
- Background Charcoal: `#212121`

---

### 5. Monetization Infrastructure 💰

**Status:** Pending (Optional)
**Priority:** Low (depends on business model)
**Estimated Effort:** 4-6 hours

**Why:** If you plan to charge for Pro features, the infrastructure needs to be in place before launch.

**Implementation Plan:**

#### 4.1 Google Play Billing Setup
- [ ] Add Google Play Billing dependency
- [ ] Create `BillingRepository` for purchase management
- [ ] Implement subscription verification
- [ ] Add purchase state monitoring
- [ ] Implement restore purchases flow
- [ ] Handle billing errors gracefully

#### 4.2 Feature Gating System
- [ ] Create `FeatureManager` to check entitlements
- [ ] Define Free vs Pro features
- [ ] Implement feature locks in UI
- [ ] Add upgrade prompts

#### 4.3 Paywall UI
- [ ] Create `ProUpgradeScreen` composable
- [ ] Design pricing display
- [ ] Add subscription benefits list
- [ ] Implement purchase flow
- [ ] Add restore purchases button

**Free Tier Features:**
- Basic 5-sensor dashboard
- Android Auto display
- Default alert thresholds
- Connection to one OBD device

**Pro Tier Features ($4.99/mo or $39/yr):**
- Custom sensor selection (beyond core 5)
- Custom alert thresholds
- Session logging and CSV export
- Multiple dashboard profiles
- Historical data graphs (future)
- Priority support

**Benefits:**
- Revenue generation
- Sustainable development
- Pro users get advanced features
- Free users still get core value

---

### 5. Error Handling & Edge Cases 🛡️

**Status:** Partial (basic error handling exists)
**Priority:** High
**Estimated Effort:** 3-4 hours

**Why:** Production apps must handle errors gracefully and provide helpful feedback.

**Implementation Plan:**

#### 5.1 Permission Denial Handling
- [ ] Create permission rationale dialogs
- [ ] Add "Open Settings" button for denied permissions
- [ ] Show friendly error messages
- [ ] Handle "Don't ask again" state

#### 5.2 Connection Error States
- [ ] Add connection timeout UI feedback
- [ ] Show specific error messages (device not found, connection failed, etc.)
- [ ] Implement retry logic with backoff
- [ ] Add manual retry button

#### 5.3 Empty/Loading States
- [ ] Add loading skeletons for sensor tiles
- [ ] Show empty state when no devices found
- [ ] Add scanning animation for device picker
- [ ] Improve "no data" state messaging

#### 5.4 Offline Mode Handling
- [ ] Detect when BLE is disabled
- [ ] Show helpful message to enable Bluetooth
- [ ] Cache last known values with staleness indicator
- [ ] Graceful degradation when disconnected

**Benefits:**
- Better user experience
- Fewer support requests
- Professional app quality
- Higher user retention

---

### 6. Polish & UX Improvements ✨

**Status:** Pending
**Priority:** Medium
**Estimated Effort:** 3-4 hours

**Why:** Small touches make the difference between good and great apps.

**Implementation Plan:**

#### 6.1 Haptic Feedback
- [ ] Add haptic feedback on button clicks
- [ ] Vibrate on critical alerts
- [ ] Tactile feedback for successful connection
- [ ] Settings toggle to enable/disable haptics

#### 6.2 Pull-to-Refresh
- [ ] Add pull-to-refresh on dashboard
- [ ] Manually trigger sensor poll
- [ ] Show refresh animation
- [ ] Prevent over-polling

#### 6.3 Loading States
- [ ] Add shimmer loading for sensor cards
- [ ] Connection progress indicator
- [ ] Scanning animation
- [ ] Better empty states

#### 6.4 Improved Error Messages
- [ ] User-friendly error text
- [ ] Actionable error messages
- [ ] Context-specific help
- [ ] Error recovery suggestions

#### 6.5 Animations (Subtle)
- [ ] Smooth value transitions
- [ ] Card elevation on press
- [ ] Fade in/out for state changes
- [ ] Keep Android Auto static (no animations)

**Benefits:**
- Premium feel
- Better user engagement
- Reduced user confusion
- Higher app store ratings

---

## 📊 Priority Order

Based on impact and effort, here's the recommended implementation order:

1. **Settings Persistence** - Users need this immediately
2. **Build Configuration** - Required for release builds
3. **Error Handling** - Prevent bad user experiences
4. **Session Reset** - Quick win for UX
5. **Polish & UX** - Nice-to-have improvements
6. **Monetization** - Only if planning paid tiers

## 🚀 Release Blockers vs. Nice-to-Haves

### Must-Have Before Release (Blockers):
- ✅ Settings Persistence
- ✅ Build Configuration & ProGuard
- ✅ Basic Error Handling
- ✅ Version Management

### Should-Have (Strongly Recommended):
- ⚠️ Session Reset with confirmation
- ⚠️ Permission rationale dialogs
- ⚠️ Connection error states
- ⚠️ Loading states

### Nice-to-Have (Post-Launch):
- 💡 Monetization (if business model requires)
- 💡 Haptic feedback
- 💡 Pull-to-refresh
- 💡 Subtle animations

## 📝 Next Steps

1. ✅ Document Phase 5 plan (this file)
2. 🔄 Implement settings persistence with DataStore
3. 🔄 Set up build configuration
4. 🔄 Improve error handling
5. 🔄 Add final polish
6. 🔄 Prepare for beta testing

## 📖 Related Documentation

- [IMPLEMENTATION_ROADMAP.md](IMPLEMENTATION_ROADMAP.md) - Full project roadmap
- [PHASE4_SUMMARY.md](PHASE4_SUMMARY.md) - Sensor Details & Android Auto implementation
- [BLE_IMPLEMENTATION_SUMMARY.md](BLE_IMPLEMENTATION_SUMMARY.md) - BLE integration details

---

**Status:** Phase 5 Planning Complete - Ready for Implementation
**Next Task:** Implement Settings Persistence with Proto DataStore
