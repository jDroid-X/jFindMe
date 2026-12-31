package com.jdroidx.jfindme.ui.settings

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.jdroidx.jfindme.data.repository.DeviceRepository
import com.jdroidx.jfindme.data.remote.FirebaseComm
import com.jdroidx.jfindme.ui.base.BaseViewModel
import com.jdroidx.jfindme.utils.SystemLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * ProfileViewModel: Tier 1 Identity Hub Manager.
 */
class ProfileViewModel(application: Application) : BaseViewModel(application) {
    private val _saveSuccess = MutableLiveData<Boolean?>()
    val saveSuccess: LiveData<Boolean?> get() = _saveSuccess

    private val _partialSaveWarning = MutableLiveData<String?>()
    val partialSaveWarning: LiveData<String?> get() = _partialSaveWarning

    fun resetSaveState() {
        _saveSuccess.value = null
        _partialSaveWarning.value = null
    }

    private val _profileData = MutableLiveData<Map<String, Any>>()
    val profileData: LiveData<Map<String, Any>> get() = _profileData

    private val _aclDossier = MutableLiveData<com.jdroidx.jfindme.data.model.ProfileAclDossier>()
    val aclDossier: LiveData<com.jdroidx.jfindme.data.model.ProfileAclDossier> get() = _aclDossier

    private val _loadingState = MutableLiveData<String>()
    val loadingState: LiveData<String> get() = _loadingState

    private val _validationErrorField = MutableLiveData<String>()
    val validationErrorField: LiveData<String> get() = _validationErrorField

    private val _countriesList = MutableLiveData<List<String>>()
    val countriesList: LiveData<List<String>> get() = _countriesList

    private val _statesList = MutableLiveData<List<String>>()
    val statesList: LiveData<List<String>> get() = _statesList

    private val _citiesList = MutableLiveData<List<String>>()
    val citiesList: LiveData<List<String>> get() = _citiesList

    @JvmOverloads
    fun fetchProfile(context: Context = getApplication()) {
        // 🧬 Hardware Root Anchor: Master Identity Resolution anchored to silicon identity
        val safeUid = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
        try {
            com.jdroidx.jfindme.engine.sync.AvatarSyncEngine.ensureLocalAvatarSynchronized(context)
        } catch (_: Exception) {}
        processProfileWithAgentId(context, safeUid)
    }

    private fun processProfileWithAgentId(context: Context, safeUid: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val db = DeviceRepository.getInstance(context)
            val localDossier = db.getLocalDossier(safeUid)
            
            if (localDossier.isNotEmpty() && !localDossier["fullName"].isNullOrEmpty()) {
                _profileData.postValue(localDossier)
                _aclDossier.postValue(com.jdroidx.jfindme.data.model.ProfileAclDossier.fromMap(localDossier))
                SystemLogger.i("IdentityHub", "Local Tier 1 Truth Verified for $safeUid")
                auditHardwareSignature(context)
            } else {
                // 🛡️ TIER 2 FALLBACK: Pre-populate from Hardware Identity & Registry
                val fallback = db.getIdentityProfileFallback(safeUid).toMutableMap()
                
                // 🧪 Inject from SharedPreferences Registry if available
                val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
                val regEmail = prefs.getString("email", "")
                if (!regEmail.isNullOrEmpty()) {
                    fallback["email"] = regEmail
                    fallback["userEmail"] = regEmail
                }
                val regPhone = prefs.getString("user_phone", "")
                if (!regPhone.isNullOrEmpty()) fallback["phone"] = regPhone
                val regAddress = prefs.getString("user_address", "")
                if (!regAddress.isNullOrEmpty()) fallback["address"] = regAddress
                val regDob = prefs.getString("user_dob", "")
                if (!regDob.isNullOrEmpty()) fallback["dob"] = regDob
                val regGender = prefs.getString("user_gender", "")
                if (!regGender.isNullOrEmpty()) fallback["gender"] = regGender
                val regCity = prefs.getString("user_city", "")
                if (!regCity.isNullOrEmpty()) fallback["city"] = regCity
                val regState = prefs.getString("user_state", "")
                if (!regState.isNullOrEmpty()) fallback["state"] = regState
                val regCountry = prefs.getString("user_country", "")
                if (!regCountry.isNullOrEmpty()) fallback["country"] = regCountry
                val regPincode = prefs.getString("user_pincode", "")
                if (!regPincode.isNullOrEmpty()) fallback["pincode"] = regPincode
                val regOrg = prefs.getString("org_name", null)?.takeIf { it.isNotEmpty() } ?: prefs.getString("user_org", "")
                if (!regOrg.isNullOrEmpty()) fallback["org_name"] = regOrg
                val regDept = prefs.getString("department", null)?.takeIf { it.isNotEmpty() } ?: prefs.getString("user_dept", "")
                if (!regDept.isNullOrEmpty()) fallback["dept_name"] = regDept

                if (fallback.isNotEmpty()) {
                    _profileData.postValue(fallback)
                    _aclDossier.postValue(com.jdroidx.jfindme.data.model.ProfileAclDossier.fromMap(fallback))
                    SystemLogger.i("IdentityHub", "Tier 2 Fallback Active for $safeUid")
                }

                // 🧬 FALLBACK: Deep-Cloud Lookup FIRST to prevent blanking cloud dossier on fresh installs
                FirebaseComm.devicesRef.child(safeUid).child("profile").get().addOnSuccessListener { snapshot ->
                    if (snapshot.exists()) {
                        @Suppress("UNCHECKED_CAST")
                        val cloudMap = snapshot.value as? Map<String, Any> ?: return@addOnSuccessListener
                        val mergedMap = _profileData.value?.toMutableMap() ?: mutableMapOf()
                        cloudMap.forEach { (k, v) -> 
                            if (v.toString().isNotBlank()) {
                                mergedMap[k] = v.toString()
                            }
                        }
                        
                        _profileData.postValue(mergedMap)
                        val syncedAcl = com.jdroidx.jfindme.data.model.ProfileAclDossier.fromMap(mergedMap)
                        _aclDossier.postValue(syncedAcl)
                        com.jdroidx.jfindme.data.model.ProfileAclDossier.saveToLocal(context, syncedAcl)
                        viewModelScope.launch(Dispatchers.IO) { 
                            val dossier = mergedMap.mapValues { (_, value) -> value.toString() }
                            val finalName = (mergedMap["userName"] ?: mergedMap["fullName"] ?: mergedMap["name"])?.toString()
                            db.commitAnalyticalDossier(safeUid, dossier, name = finalName) 
                            // Update SharedPreferences registry
                            prefs.edit().apply {
                                val customPhoto = java.io.File(context.filesDir, "avatars/custom_photo.png")
                                val agentCustomPhoto = java.io.File(context.filesDir, "avatars/${safeUid}_custom.png")
                                val equipped = mergedMap["equipped_avatar_id"]?.toString()?.toIntOrNull() ?: prefs.getInt("equipped_avatar_id", -1)
                                val av = if (equipped == -1 || customPhoto.exists() || (agentCustomPhoto.exists() && agentCustomPhoto.length() > 0)) {
                                    "AV_${safeUid}_01"
                                } else {
                                    mergedMap["avatar_id"]?.toString()
                                }
                                if (!av.isNullOrEmpty()) putString("avatar_id", av)
                                val ph = mergedMap["phone"]?.toString()
                                if (!ph.isNullOrEmpty()) putString("user_phone", ph)
                                val addr = mergedMap["address"]?.toString()
                                if (!addr.isNullOrEmpty()) putString("user_address", addr)
                                val dob = mergedMap["dob"]?.toString()
                                if (!dob.isNullOrEmpty()) putString("user_dob", dob)
                                val gen = mergedMap["gender"]?.toString()
                                if (!gen.isNullOrEmpty()) putString("user_gender", gen)
                                val ct = mergedMap["city"]?.toString()
                                if (!ct.isNullOrEmpty()) putString("user_city", ct)
                                val st = mergedMap["state"]?.toString()
                                if (!st.isNullOrEmpty()) putString("user_state", st)
                                val cntry = mergedMap["country"]?.toString()
                                if (!cntry.isNullOrEmpty()) putString("user_country", cntry)
                                val pin = mergedMap["pincode"]?.toString()
                                if (!pin.isNullOrEmpty()) putString("user_pincode", pin)
                                val org = mergedMap["org_name"]?.toString()
                                if (!org.isNullOrEmpty()) {
                                    putString("org_name", org)
                                    putString("user_org", org)
                                }
                                val dpt = mergedMap["dept_name"]?.toString()
                                if (!dpt.isNullOrEmpty()) {
                                    putString("department", dpt)
                                    putString("user_dept", dpt)
                                }
                                apply()
                            }
                            auditHardwareSignature(context)
                        }
                    } else {
                        auditHardwareSignature(context)
                    }
                }.addOnFailureListener {
                    auditHardwareSignature(context)
                }
            }
        }
    }

    private fun auditHardwareSignature(context: Context) {
        // [Variables] | [Constants] | [Dependencies] | [Integration Points]
        // Non-blocking hardware audit: ensures local SQLite analytical record is always synced
        val finalAgentId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
        val authUid = FirebaseAuth.getInstance().uid ?: finalAgentId
        
        viewModelScope.launch(Dispatchers.IO) {
                val db = DeviceRepository.getInstance(context)
                
                // 🧬 V69.8: Hydrated Heartbeat (The Waterfall Fix)
                // Fetch the COMPLETE local truth before syncing to prevent cloud-wiping of identity/location metadata.
                val localTruth = db.getForensicDossierComplete(finalAgentId)
                
                val hwSpecs = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getHardwareSpecs(context)

                val hardwareMetadata = mutableMapOf<String, Any>(
                    "model" to hwSpecs.model,
                    "brand" to hwSpecs.brand,
                    "board" to hwSpecs.board,
                    "hardware" to hwSpecs.hardware,
                    "device_name" to hwSpecs.deviceName,
                    "imei" to hwSpecs.imei1,
                    "imei_1" to hwSpecs.imei1,
                    "imei_2" to hwSpecs.imei2,
                    "is_dual_sim" to hwSpecs.isDualSim,
                    "fingerprint" to android.os.Build.FINGERPRINT,
                    "os_version" to android.os.Build.VERSION.RELEASE,
                    "manufacturer" to android.os.Build.MANUFACTURER
                )

                // Merge Local Truth + Hardware Metadata
                val fullPayload = localTruth.toMutableMap()
                fullPayload.putAll(hardwareMetadata)

                // TIER 2: Hardware Matrix Alignment (Waterfall Heartbeat)
                val hardwareId = fullPayload["uid_2"]?.toString()?.takeIf { it.isNotBlank() } ?: com.jdroidx.jfindme.utils.DeviceIdentityHelper.getHardwareUid(context)
                if (FirebaseAuth.getInstance().uid != null) {
                    FirebaseComm.syncForensicHeartbeat(authUid, finalAgentId, hardwareId, fullPayload)
                }
                db.syncDeviceAnalytical(
                    uid1 = finalAgentId,
                    deviceId = hardwareId,
                    model = hwSpecs.model,
                    imei = hwSpecs.imei1,
                    rooted = false,
                    fingerprint = android.os.Build.FINGERPRINT,
                    brand = hwSpecs.brand,
                    board = hwSpecs.board,
                    hardware = hwSpecs.hardware,
                    deviceName = hwSpecs.deviceName,
                    imei1 = hwSpecs.imei1,
                    imei2 = hwSpecs.imei2,
                    isDualSim = hwSpecs.isDualSim
                )
            }
    }

    @JvmOverloads
    fun verifyAndSaveProfile(
        context: Context,
        nameVal: String, phoneVal: String, dobVal: String, genderIdx: Int, genderVal: String,
        countryIdentifying: Boolean, pincodeVal: String,
        cVal: String, sVal: String, cityVal: String, famStr: String, friendStr: String,
        addressVal: String, emergencyNoteVal: String,
        orgName: String, deptName: String,
        prefs: SharedPreferences,
        ignoreValidation: Boolean = false,
        aclDossier: com.jdroidx.jfindme.data.model.ProfileAclDossier? = null
    ) {
        val missingFields = collectMissingMandatoryFields(
            nameVal, phoneVal, dobVal, genderVal, cVal, sVal, cityVal, pincodeVal
        )

        if (!ignoreValidation) {
            if (!com.jdroidx.jfindme.engine.domain.NameFormatValidator.isValid(nameVal)) {
                _validationErrorField.value = "name"
                _errorMessage.value = "Please enter a valid Name (at least 2 characters)."
                return
            }
            if (phoneVal.isNotBlank() && !com.jdroidx.jfindme.engine.domain.PhoneNumberUtil.isValidNumber(phoneVal)) {
                _validationErrorField.value = "phone"
                _errorMessage.value = "Please enter a valid Mobile Number (10-15 digits)."
                return
            }
            if (pincodeVal.isNotBlank() && !com.jdroidx.jfindme.engine.domain.PincodeValidator.isValid(pincodeVal)) {
                _validationErrorField.value = "pincode"
                _errorMessage.value = "Please enter a valid 6-digit ZipCode / Pincode."
                return
            }
        }

        // [Variables] | [Constants] | [Dependencies] | [Integration Points]
        // Fallback to local safeUid so offline profile edits save to SQLite and SharedPreferences
        val safeUid = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
        val authUid = FirebaseAuth.getInstance().uid ?: safeUid
        _isLoading.value = true
        if (safeUid.isEmpty()) {
             _isLoading.postValue(false)
             return
        }
        
        viewModelScope.launch(Dispatchers.Main) {
                val db = DeviceRepository.getInstance(context)
                val existingTruth = withContext(Dispatchers.IO) { db.getForensicDossierComplete(safeUid) }
                val rawBaseId = prefs.getInt("equipped_avatar_id", 1)
                val dynIdx = com.jdroidx.jfindme.utils.AvatarLoader.getResolvedAvatarIndex(rawBaseId)
                val photoSeq = prefs.getInt("custom_avatar_seq", 1)
                val customAvatarTag = String.format(java.util.Locale.US, "AV_%s_%02d", safeUid, photoSeq)
                val avatarId = if (dynIdx == -1) customAvatarTag else "avatar_custom_$dynIdx"
                val hardwareId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getHardwareUid(context)
                
                val profilePayload = existingTruth.toMutableMap()
                profilePayload.putAll(mapOf(
                    "name" to nameVal, 
                    "avatar_id" to avatarId,
                    "phone" to phoneVal, 
                    "dob" to dobVal, 
                    "gender" to genderVal, 
                    "country" to cVal,
                    "state" to sVal, 
                    "city" to cityVal, 
                    "pincode" to pincodeVal,
                    "address" to addressVal, 
                    "emergency_note" to emergencyNoteVal, 
                    "org_name" to orgName, 
                    "dept_name" to deptName,
                    "updated_at" to FirebaseComm.getForensicTimestamp()
                ))

                aclDossier?.let { dossier ->
                    profilePayload.putAll(dossier.toPayloadMap())
                    _aclDossier.postValue(dossier)
                }

                // [Variables] | [Constants] | [Dependencies] | [Integration Points]
                // Variables: nameVal, phoneVal, dobVal, genderVal, cVal, sVal, cityVal, pincodeVal, addressVal, orgName, deptName
                // Dependencies: SharedPreferences, system_registry
                // Integration Points: fetchProfile Tier 2 Fallback, AuthViewModel rehydration SSOT
                val pEdit = prefs.edit()
                    .putString("user_nickname", nameVal)
                    .putString("fullName", nameVal)
                    .putString("userName", nameVal)
                    .putString("owner_name", nameVal)
                    .putString("user_phone", phoneVal)
                    .putString("user_dob", dobVal)
                    .putString("user_gender", genderVal)
                    .putString("user_country", cVal)
                    .putString("user_state", sVal)
                    .putString("user_city", cityVal)
                    .putString("user_pincode", pincodeVal)
                    .putString("user_address", addressVal)
                    .putString("org_name", orgName)
                    .putString("department", deptName)
                    .putString("user_org", orgName)
                    .putString("user_dept", deptName)

                pEdit.apply()
                if (aclDossier != null) {
                    com.jdroidx.jfindme.data.model.ProfileAclDossier.saveToLocal(context, aclDossier)
                }

                val activeGrp = _profileData.value?.get("active_group") as? String
                val allowCloudPush = aclDossier?.cloudSyncEnabled ?: com.jdroidx.jfindme.data.model.ProfileAclDossier.loadFromLocal(context).cloudSyncEnabled
                if (allowCloudPush) {
                    FirebaseComm.syncForensicHeartbeat(authUid, safeUid, hardwareId, profilePayload, activeGrp)
                }
                
                launch(Dispatchers.IO) {
                    val dossier = profilePayload.mapValues { (_, value) -> value.toString() }
                    val orgDossier = mutableMapOf("orgName" to orgName, "deptName" to deptName, "userAddress" to addressVal)
                    existingTruth["designation"]?.toString()?.takeIf { it.isNotBlank() }?.let { orgDossier["designation"] = it }
                    val effectiveGrp = if (!activeGrp.isNullOrBlank() && activeGrp != "DEFAULT_GROUP") activeGrp else com.jdroidx.jfindme.utils.RegistryManager.getEffectiveActiveGroup(context)
                    val groupDisplayName = prefs.getString("user_group_nickname", null)?.takeIf { it.isNotBlank() } ?: "Circle ($effectiveGrp)"
                    val groupData = mapOf("group_id" to effectiveGrp, "group_name" to groupDisplayName)
                    
                    // [Variables] cleanHwUid: String, canonicalHwUid: String | [Constants] None | [Dependencies] FirebaseComm.sanitizeAgentId | [Integration Points] executeTieredHandshake SSOT
                    val cleanHwUid = FirebaseComm.sanitizeAgentId(hardwareId)
                    val canonicalHwUid = "HW_$cleanHwUid"
                    db.executeTieredHandshake(
                        authUid, safeUid, canonicalHwUid, safeUid,
                        dossier, orgDossier, null, groupData, null, null, null
                    )
                    db.updateDeviceIdentityAndAvatar(safeUid, nameVal, avatarId)
                    com.jdroidx.jfindme.engine.map.MultiMarkerEngine.invalidateDevice(safeUid)
                    
                    FirebaseComm.logChange(safeUid, FirebaseComm.LOG_ITEM_PROFILE, "PROFILE_SAVE", safeUid, profilePayload)
                    com.jdroidx.jfindme.engine.sync.AvatarSyncEngine.propagateAvatarUpdate(safeUid, avatarId, nameVal)
                    com.jdroidx.jfindme.engine.sync.MasterDataSyncSentinel.notifyMasterDataChanged(
                        context,
                        com.jdroidx.jfindme.engine.sync.MasterDataSyncSentinel.CATEGORY_PROFILE,
                        com.jdroidx.jfindme.engine.sync.MasterDataSyncSentinel.TYPE_UPDATE,
                        safeUid,
                        profilePayload
                    )
                }
                    
                launch(Dispatchers.Main) {
                    _isLoading.value = false
                    if (missingFields.isEmpty()) {
                        _partialSaveWarning.value = null
                        _saveSuccess.value = true
                    } else {
                        // Allow saving all entered fields even when mandatory items are incomplete,
                        // and emit the missing fields list so the View surfaces a relevant notification.
                        _partialSaveWarning.value = missingFields.joinToString(", ")
                        _saveSuccess.value = true
                    }
                }
            }
        }

    init {
        _countriesList.value = listOf(
            "India", "USA", "Indonesia", "UK", "Canada", "Australia", 
            "UAE", "Singapore", "Japan", "Germany", "France", "Brazil", "Russia", "Other"
        )
        _statesList.value = listOf("Select Country First")
        _citiesList.value = listOf("Select State First")
    }

    fun onCountrySelected(country: String) {
        fetchStatesList(country)
        _citiesList.value = emptyList()
    }

    fun onStateSelected(state: String) {
        fetchCitiesList("", state)
    }

    fun fetchStatesList(country: String) {
        val list = when (country) {
            "India" -> listOf("Maharashtra", "Delhi", "Karnataka", "Tamil Nadu", "Gujarat", "Uttar Pradesh", "West Bengal", "Telangana", "Rajasthan", "Punjab", "Haryana", "Bihar", "Madhya Pradesh")
            "USA" -> listOf("California", "Texas", "New York", "Florida", "Illinois", "Washington", "Pennsylvania", "Ohio", "Georgia", "North Carolina", "Michigan")
            "Indonesia" -> listOf("DKI Jakarta", "Jawa Barat", "Jawa Timur", "Jawa Tengah", "Banten", "Sumatera Utara", "Bali", "Sulawesi Selatan")
            "UK" -> listOf("England", "Scotland", "Wales", "Northern Ireland")
            else -> listOf("State 1", "State 2", "Select Other")
        }
        _statesList.value = list
    }

    fun fetchCitiesList(country: String, state: String) {
        val domainCities = com.jdroidx.jfindme.engine.domain.GeographicLookupRepository.getCitiesForState(getApplication(), state)
        val list = if (domainCities.isNotEmpty()) {
            domainCities
        } else {
            when (state) {
                "Banten" -> listOf("Tangerang", "Serang", "Cilegon")
                "DKI Jakarta" -> listOf("Jakarta Pusat", "Jakarta Selatan", "Jakarta Barat", "Jakarta Timur", "Jakarta Utara")
                "Jawa Barat" -> listOf("Bandung", "Bekasi", "Depok", "Bogor", "Cimahi")
                "Jawa Timur" -> listOf("Surabaya", "Malang", "Sidoarjo", "Gresik", "Kediri")
                else -> listOf("City Zone 1", "City Zone 2", "Select Other")
            }
        }
        _citiesList.value = list
    }

    fun fetchNetworkLocation() {
        viewModelScope.launch {
            kotlinx.coroutines.delay(1000)
        }
    }

    fun equipAvatar(prefs: SharedPreferences, id: Int, vrmPath: String?) {
        val editor = prefs.edit().putInt("equipped_avatar_id", id)
        if (vrmPath != null) editor.putString("equipped_vrm_string", vrmPath)
        editor.apply()
        
        // [Variables] | [Constants] | [Dependencies] | [Integration Points]
        // Non-blocking avatar equip: updates local SharedPreferences and SQLite immediately
        val finalId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(getApplication())
        val photoSeq = prefs.getInt("custom_avatar_seq", 1)
        val customAvatarTag = String.format(java.util.Locale.US, "AV_%s_%02d", finalId, photoSeq)
        val dynIdx = com.jdroidx.jfindme.utils.AvatarLoader.getResolvedAvatarIndex(id)
        val resolvedAvatarId = if (dynIdx == -1) customAvatarTag else "avatar_custom_$dynIdx"
        val updates = mutableMapOf<String, Any>(
            "equipped_avatar_id" to id,
            "avatar_id" to resolvedAvatarId,
            "updated_at" to FirebaseComm.getForensicTimestamp()
        )
        if (vrmPath != null) updates["equipped_vrm_string"] = vrmPath

        FirebaseComm.devicesRef.child(finalId).child("profile").updateChildren(updates)

        try {
            val db = DeviceRepository.getInstance(getApplication())
            val nick = com.jdroidx.jfindme.utils.RegistryManager.getUserNickname(getApplication())
            db.updateDeviceIdentityAndAvatar(finalId, nick, resolvedAvatarId)
        } catch (e: Exception) {}

        com.jdroidx.jfindme.utils.AvatarLoader.clearCache()

        com.jdroidx.jfindme.engine.sync.AvatarSyncEngine.propagateAvatarUpdate(
            finalId,
            resolvedAvatarId,
            com.jdroidx.jfindme.utils.RegistryManager.getUserNickname(getApplication())
        )
            FirebaseComm.logChange(finalId, FirebaseComm.LOG_ITEM_PROFILE, "AVATAR_EQUIP", finalId, updates)
    }

    fun equipAvatar(prefs: SharedPreferences, id: Int) {
        equipAvatar(prefs, id, null)
    }

    fun executeCloudMatrixRestore(prefs: SharedPreferences, group: String, csv: String?) {
        prefs.edit().putString("active_group", group).apply()
        if (csv != null) prefs.edit().putString("linked_devices_csv", csv).apply()
        prefs.edit().remove("unresolved_cloud_hub").remove("unresolved_cloud_links").apply()
    }

    fun executeCloudMatrixIgnore(prefs: SharedPreferences) {
        prefs.edit().remove("unresolved_cloud_hub").remove("unresolved_cloud_links").apply()
    }

    val currentUserId: String? get() = FirebaseAuth.getInstance().uid

    fun equipCustomAvatar(prefs: SharedPreferences) {
        // Equip standard ID -1 for custom hardware photos
        equipAvatar(prefs, -1, null)
    }

    private fun collectMissingMandatoryFields(
        nameVal: String?,
        phoneVal: String?,
        dobVal: String?,
        genderVal: String?,
        countryVal: String?,
        stateVal: String?,
        cityVal: String?,
        pincodeVal: String?
    ): List<String> {
        val missing = mutableListOf<String>()
        if (nameVal.isNullOrBlank()) missing.add("Name")
        if (phoneVal.isNullOrBlank()) missing.add("Mobile Number")
        if (dobVal.isNullOrBlank() || dobVal == "Select Birthday") missing.add("Birthday")
        if (genderVal.isNullOrBlank() || genderVal == "Select Gender") missing.add("Gender")
        if (countryVal.isNullOrBlank() || countryVal == "Select Country" || countryVal == "Identifying...") missing.add("Country")
        if (stateVal.isNullOrBlank() || stateVal == "Select State" || stateVal == "Identifying...") missing.add("State")
        if (cityVal.isNullOrBlank() || cityVal == "Select City" || cityVal == "Identifying...") missing.add("City")
        if (pincodeVal.isNullOrBlank()) missing.add("Pincode / ZipCode")
        return missing
    }

    /**
     * 🚀 QA Logic: Identity Matrix Integrity - Check for missing fields
     * Returns a string with missing mandatory fields or null if complete.
     */
    fun getMissingMandatoryFields(prefs: SharedPreferences): String? {
        val missing = collectMissingMandatoryFields(
            prefs.getString("user_nickname", ""),
            prefs.getString("user_phone", ""),
            prefs.getString("user_dob", ""),
            prefs.getString("user_gender", "Select Gender"),
            prefs.getString("user_country", "Select Country"),
            prefs.getString("user_state", "Select State"),
            prefs.getString("user_city", "Select City"),
            prefs.getString("user_pincode", "")
        )
        return if (missing.isEmpty()) null else missing.joinToString("\n")
    }

    fun logout() {
        FirebaseAuth.getInstance().signOut()
    }
}
