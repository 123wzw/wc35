import 'dart:async';
import 'package:flutter/foundation.dart';
import '../models/device.dart';
import 'api_service.dart';

class DeviceProvider with ChangeNotifier {
  final ApiService _apiService;
  Timer? _refreshTimer;

  DeviceProvider({ApiService? apiService})
      : _apiService = apiService ?? ApiService();

  DeviceStats? _deviceStats;
  List<HeatmapData>? _heatmapData;
  Map<RoomZone, List<Device>>? _groupedDevices;
  bool _isLoading = false;
  String? _error;

  DeviceStats? get deviceStats => _deviceStats;
  List<HeatmapData>? get heatmapData => _heatmapData;
  Map<RoomZone, List<Device>>? get groupedDevices => _groupedDevices;
  bool get isLoading => _isLoading;
  String? get error => _error;

  Future<void> loadAllData() async {
    _isLoading = true;
    _error = null;
    notifyListeners();

    try {
      await Future.wait([
        _loadDeviceStats(),
        _loadHeatmapData(),
        _loadGroupedDevices(),
      ]);
    } catch (e) {
      _error = e.toString();
    } finally {
      _isLoading = false;
      notifyListeners();
    }
  }

  Future<void> _loadDeviceStats() async {
    try {
      _deviceStats = await _apiService.getDeviceStats();
    } catch (e) {
      debugPrint('加载设备统计失败: $e');
    }
  }

  Future<void> _loadHeatmapData() async {
    try {
      _heatmapData = await _apiService.getHeatmapData();
    } catch (e) {
      debugPrint('加载热力图数据失败: $e');
    }
  }

  Future<void> _loadGroupedDevices() async {
    try {
      _groupedDevices = await _apiService.getDevicesGrouped();
    } catch (e) {
      debugPrint('加载分组设备失败: $e');
    }
  }

  Future<void> refreshData() async {
    await Future.wait([
      _loadDeviceStats(),
      _loadHeatmapData(),
      _loadGroupedDevices(),
    ]);
    notifyListeners();
  }

  Future<CommandResponse> sendSelfCheckCommand(String deviceId) async {
    try {
      final response = await _apiService.sendSelfCheckCommandGet(deviceId);
      await refreshData();
      return response;
    } catch (e) {
      rethrow;
    }
  }

  void startAutoRefresh({Duration interval = const Duration(seconds: 5)}) {
    stopAutoRefresh();
    _refreshTimer = Timer.periodic(interval, (_) {
      refreshData();
    });
  }

  void stopAutoRefresh() {
    _refreshTimer?.cancel();
    _refreshTimer = null;
  }

  @override
  void dispose() {
    stopAutoRefresh();
    super.dispose();
  }
}
