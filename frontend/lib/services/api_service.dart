import 'dart:convert';
import 'package:http/http.dart' as http;
import '../models/device.dart';

class ApiService {
  final String baseUrl;

  ApiService({this.baseUrl = 'http://localhost:8080'});

  Future<DeviceStats> getDeviceStats() async {
    final response = await http.get(Uri.parse('$baseUrl/api/devices/stats'));
    if (response.statusCode == 200) {
      return DeviceStats.fromJson(json.decode(response.body));
    }
    throw Exception('获取设备统计失败');
  }

  Future<List<HeatmapData>> getHeatmapData() async {
    final response = await http.get(Uri.parse('$baseUrl/api/monitor/heatmap'));
    if (response.statusCode == 200) {
      List<dynamic> jsonList = json.decode(response.body);
      return jsonList.map((json) => HeatmapData.fromJson(json)).toList();
    }
    throw Exception('获取热力图数据失败');
  }

  Future<List<Device>> getDevices({RoomZone? zone, bool? online}) async {
    String url = '$baseUrl/api/devices';
    List<String> params = [];
    if (zone != null) {
      params.add('zone=${zone.toString().split('.').last}');
    }
    if (online != null) {
      params.add('online=$online');
    }
    if (params.isNotEmpty) {
      url += '?${params.join('&')}';
    }

    final response = await http.get(Uri.parse(url));
    if (response.statusCode == 200) {
      List<dynamic> jsonList = json.decode(response.body);
      return jsonList.map((json) => Device.fromJson(json)).toList();
    }
    throw Exception('获取设备列表失败');
  }

  Future<Map<RoomZone, List<Device>>> getDevicesGrouped() async {
    final response = await http.get(Uri.parse('$baseUrl/api/devices/grouped'));
    if (response.statusCode == 200) {
      Map<String, dynamic> jsonMap = json.decode(response.body);
      Map<RoomZone, List<Device>> result = {};
      jsonMap.forEach((key, value) {
        RoomZone zone = RoomZoneExtension.fromString(key);
        List<dynamic> deviceList = value;
        result[zone] = deviceList.map((d) => Device.fromJson(d)).toList();
      });
      return result;
    }
    throw Exception('获取分组设备失败');
  }

  Future<CommandResponse> sendSelfCheckCommand(String deviceId) async {
    final response = await http.post(
      Uri.parse('$baseUrl/api/commands/self-check'),
      headers: {'Content-Type': 'application/json'},
      body: json.encode({
        'deviceId': deviceId,
        'commandType': 'SELF_CHECK',
      }),
    );
    if (response.statusCode == 200) {
      return CommandResponse.fromJson(json.decode(response.body));
    }
    throw Exception('发送自检命令失败: ${response.body}');
  }

  Future<CommandResponse> sendSelfCheckCommandGet(String deviceId) async {
    final response = await http.get(
      Uri.parse('$baseUrl/api/commands/$deviceId/self-check'),
    );
    if (response.statusCode == 200) {
      return CommandResponse.fromJson(json.decode(response.body));
    }
    throw Exception('发送自检命令失败: ${response.body}');
  }

  Future<Device> getDevice(String deviceId) async {
    final response = await http.get(Uri.parse('$baseUrl/api/devices/$deviceId'));
    if (response.statusCode == 200) {
      return Device.fromJson(json.decode(response.body));
    } else if (response.statusCode == 404) {
      throw Exception('设备不存在');
    }
    throw Exception('获取设备信息失败');
  }

  Future<Map<String, dynamic>> getOverview() async {
    final response = await http.get(Uri.parse('$baseUrl/api/monitor/overview'));
    if (response.statusCode == 200) {
      return json.decode(response.body);
    }
    throw Exception('获取概览数据失败');
  }
}
