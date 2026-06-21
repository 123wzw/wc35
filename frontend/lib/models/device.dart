import 'package:flutter/foundation.dart';

enum RoomZone { ZONE_A, ZONE_B }

extension RoomZoneExtension on RoomZone {
  String get displayName {
    switch (this) {
      case RoomZone.ZONE_A:
        return 'A区';
      case RoomZone.ZONE_B:
        return 'B区';
    }
  }

  static RoomZone fromString(String value) {
    return RoomZone.values.firstWhere(
      (e) => e.toString().split('.').last == value,
      orElse: () => RoomZone.ZONE_A,
    );
  }
}

class Device {
  final String deviceId;
  final RoomZone zone;
  final bool online;
  final DateTime? lastHeartbeat;
  final DateTime? registeredAt;
  final double cpuTemp;
  final double memoryUsage;

  Device({
    required this.deviceId,
    required this.zone,
    required this.online,
    this.lastHeartbeat,
    this.registeredAt,
    required this.cpuTemp,
    required this.memoryUsage,
  });

  factory Device.fromJson(Map<String, dynamic> json) {
    return Device(
      deviceId: json['deviceId'] as String,
      zone: RoomZoneExtension.fromString(json['zone'] as String),
      online: json['online'] as bool,
      lastHeartbeat: json['lastHeartbeat'] != null
          ? DateTime.parse(json['lastHeartbeat'] as String)
          : null,
      registeredAt: json['registeredAt'] != null
          ? DateTime.parse(json['registeredAt'] as String)
          : null,
      cpuTemp: (json['cpuTemp'] as num).toDouble(),
      memoryUsage: (json['memoryUsage'] as num).toDouble(),
    );
  }

  Map<String, dynamic> toJson() {
    return {
      'deviceId': deviceId,
      'zone': zone.toString().split('.').last,
      'online': online,
      'lastHeartbeat': lastHeartbeat?.toIso8601String(),
      'registeredAt': registeredAt?.toIso8601String(),
      'cpuTemp': cpuTemp,
      'memoryUsage': memoryUsage,
    };
  }

  Device copyWith({
    String? deviceId,
    RoomZone? zone,
    bool? online,
    DateTime? lastHeartbeat,
    DateTime? registeredAt,
    double? cpuTemp,
    double? memoryUsage,
  }) {
    return Device(
      deviceId: deviceId ?? this.deviceId,
      zone: zone ?? this.zone,
      online: online ?? this.online,
      lastHeartbeat: lastHeartbeat ?? this.lastHeartbeat,
      registeredAt: registeredAt ?? this.registeredAt,
      cpuTemp: cpuTemp ?? this.cpuTemp,
      memoryUsage: memoryUsage ?? this.memoryUsage,
    );
  }
}

class HeatmapData {
  final RoomZone zone;
  final double avgCpuTemp;
  final double avgMemoryUsage;
  final int deviceCount;
  final int onlineCount;
  final double loadScore;

  HeatmapData({
    required this.zone,
    required this.avgCpuTemp,
    required this.avgMemoryUsage,
    required this.deviceCount,
    required this.onlineCount,
    required this.loadScore,
  });

  factory HeatmapData.fromJson(Map<String, dynamic> json) {
    return HeatmapData(
      zone: RoomZoneExtension.fromString(json['zone'] as String),
      avgCpuTemp: (json['avgCpuTemp'] as num).toDouble(),
      avgMemoryUsage: (json['avgMemoryUsage'] as num).toDouble(),
      deviceCount: json['deviceCount'] as int,
      onlineCount: json['onlineCount'] as int,
      loadScore: (json['loadScore'] as num).toDouble(),
    );
  }

  Map<String, dynamic> toJson() {
    return {
      'zone': zone.toString().split('.').last,
      'avgCpuTemp': avgCpuTemp,
      'avgMemoryUsage': avgMemoryUsage,
      'deviceCount': deviceCount,
      'onlineCount': onlineCount,
      'loadScore': loadScore,
    };
  }
}

class CommandResponse {
  final String deviceId;
  final String commandType;
  final bool success;
  final String result;
  final int executionTimeMs;
  final DateTime timestamp;

  CommandResponse({
    required this.deviceId,
    required this.commandType,
    required this.success,
    required this.result,
    required this.executionTimeMs,
    required this.timestamp,
  });

  factory CommandResponse.fromJson(Map<String, dynamic> json) {
    return CommandResponse(
      deviceId: json['deviceId'] as String,
      commandType: json['commandType'] as String,
      success: json['success'] as bool,
      result: json['result'] as String,
      executionTimeMs: json['executionTimeMs'] as int,
      timestamp: DateTime.parse(json['timestamp'] as String),
    );
  }
}

class DeviceStats {
  final int totalDevices;
  final int onlineDevices;
  final int offlineDevices;
  final bool influxDBEnabled;
  final Map<String, ZoneStats> zoneStats;

  DeviceStats({
    required this.totalDevices,
    required this.onlineDevices,
    required this.offlineDevices,
    required this.influxDBEnabled,
    required this.zoneStats,
  });

  factory DeviceStats.fromJson(Map<String, dynamic> json) {
    Map<String, ZoneStats> zoneStats = {};
    for (var zone in RoomZone.values) {
      var zoneKey = zone.toString().split('.').last;
      if (json[zoneKey] != null) {
        zoneStats[zoneKey] = ZoneStats.fromJson(json[zoneKey]);
      }
    }
    return DeviceStats(
      totalDevices: json['totalDevices'] as int,
      onlineDevices: json['onlineDevices'] as int,
      offlineDevices: json['offlineDevices'] as int,
      influxDBEnabled: json['influxDBEnabled'] as bool,
      zoneStats: zoneStats,
    );
  }
}

class ZoneStats {
  final int total;
  final int online;
  final int offline;

  ZoneStats({
    required this.total,
    required this.online,
    required this.offline,
  });

  factory ZoneStats.fromJson(Map<String, dynamic> json) {
    return ZoneStats(
      total: json['total'] as int,
      online: json['online'] as int,
      offline: json['offline'] as int,
    );
  }
}
