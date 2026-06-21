import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../services/device_provider.dart';
import '../widgets/heatmap_widget.dart';
import '../widgets/device_list_panel.dart';
import '../models/device.dart';

class MonitorPage extends StatefulWidget {
  const MonitorPage({super.key});

  @override
  State<MonitorPage> createState() => _MonitorPageState();
}

class _MonitorPageState extends State<MonitorPage> {
  late DeviceProvider _provider;
  bool _isAutoRefresh = true;

  @override
  void initState() {
    super.initState();
    _provider = Provider.of<DeviceProvider>(context, listen: false);
    _provider.loadAllData().then((_) {
      if (_isAutoRefresh) {
        _provider.startAutoRefresh(interval: const Duration(seconds: 5));
      }
    });
  }

  @override
  void dispose() {
    _provider.stopAutoRefresh();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: Row(
          children: [
            const Icon(Icons.monitor_heart, color: Colors.blue),
            const SizedBox(width: 12),
            const Text('IoT设备监控面板'),
            const SizedBox(width: 16),
            _buildStatusIndicator(),
          ],
        ),
        actions: [
          _buildAutoRefreshToggle(),
          const SizedBox(width: 8),
          IconButton(
            icon: const Icon(Icons.refresh),
            onPressed: () => _provider.refreshData(),
            tooltip: '刷新数据',
          ),
        ],
      ),
      body: RefreshIndicator(
        onRefresh: () => _provider.refreshData(),
        child: SingleChildScrollView(
          padding: const EdgeInsets.all(16.0),
          child: Consumer<DeviceProvider>(
            builder: (context, provider, child) {
              if (provider.isLoading && provider.heatmapData == null) {
                return const Center(
                  child: Padding(
                    padding: EdgeInsets.all(64.0),
                    child: Column(
                      children: [
                        CircularProgressIndicator(),
                        SizedBox(height: 16),
                        Text('正在加载监控数据...'),
                      ],
                    ),
                  ),
                );
              }

              if (provider.error != null) {
                return Center(
                  child: Padding(
                    padding: const EdgeInsets.all(64.0),
                    child: Column(
                      children: [
                        const Icon(Icons.error, color: Colors.red, size: 48),
                        const SizedBox(height: 16),
                        Text('加载失败: ${provider.error}'),
                        const SizedBox(height: 16),
                        ElevatedButton(
                          onPressed: () => provider.loadAllData(),
                          child: const Text('重新加载'),
                        ),
                      ],
                    ),
                  ),
                );
              }

              return Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  _buildStatsOverview(provider),
                  const SizedBox(height: 16),
                  if (provider.heatmapData != null)
                    HeatmapWidget(heatmapData: provider.heatmapData!),
                  const SizedBox(height: 16),
                  if (provider.groupedDevices != null)
                    DeviceListPanel(groupedDevices: provider.groupedDevices!),
                ],
              );
            },
          ),
        ),
      ),
    );
  }

  Widget _buildStatsOverview(DeviceProvider provider) {
    final stats = provider.deviceStats;
    if (stats == null) return const SizedBox.shrink();

    return Card(
      elevation: 4,
      child: Padding(
        padding: const EdgeInsets.all(16.0),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                const Icon(Icons.dashboard, color: Colors.blue),
                const SizedBox(width: 8),
                Text(
                  '系统概览',
                  style: Theme.of(context).textTheme.titleLarge?.copyWith(
                        fontWeight: FontWeight.bold,
                      ),
                ),
              ],
            ),
            const SizedBox(height: 16),
            Row(
              children: [
                _buildOverviewCard(
                  '设备总数',
                  stats.totalDevices.toString(),
                  Icons.devices,
                  Colors.blue,
                ),
                const SizedBox(width: 16),
                _buildOverviewCard(
                  '在线设备',
                  stats.onlineDevices.toString(),
                  Icons.check_circle,
                  Colors.green,
                ),
                const SizedBox(width: 16),
                _buildOverviewCard(
                  '离线设备',
                  stats.offlineDevices.toString(),
                  Icons.offline_bolt,
                  Colors.grey,
                ),
                const SizedBox(width: 16),
                _buildOverviewCard(
                  '在线率',
                  stats.totalDevices > 0
                      ? '${(stats.onlineDevices / stats.totalDevices * 100).toStringAsFixed(1)}%'
                      : '0%',
                  Icons.percent,
                  Colors.purple,
                ),
              ],
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildOverviewCard(
      String label, String value, IconData icon, Color color) {
    return Expanded(
      child: Container(
        padding: const EdgeInsets.all(16.0),
        decoration: BoxDecoration(
          color: color.withOpacity(0.05),
          borderRadius: BorderRadius.circular(12),
          border: Border.all(color: color.withOpacity(0.2)),
        ),
        child: Column(
          children: [
            Icon(icon, color: color, size: 32),
            const SizedBox(height: 8),
            Text(
              value,
              style: TextStyle(
                fontSize: 24,
                fontWeight: FontWeight.bold,
                color: color,
              ),
            ),
            Text(
              label,
              style: TextStyle(
                color: Colors.grey[600],
                fontSize: 12,
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildStatusIndicator() {
    return Consumer<DeviceProvider>(
      builder: (context, provider, child) {
        return Container(
          padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 6),
          decoration: BoxDecoration(
            color: provider.isLoading
                ? Colors.orange.withOpacity(0.1)
                : Colors.green.withOpacity(0.1),
            borderRadius: BorderRadius.circular(20),
          ),
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: [
              Container(
                width: 8,
                height: 8,
                decoration: BoxDecoration(
                  color: provider.isLoading ? Colors.orange : Colors.green,
                  shape: BoxShape.circle,
                ),
              ),
              const SizedBox(width: 6),
              Text(
                provider.isLoading ? '同步中' : '已连接',
                style: TextStyle(
                  color: provider.isLoading ? Colors.orange : Colors.green,
                  fontSize: 12,
                  fontWeight: FontWeight.w500,
                ),
              ),
            ],
          ),
        );
      },
    );
  }

  Widget _buildAutoRefreshToggle() {
    return Tooltip(
      message: _isAutoRefresh ? '关闭自动刷新' : '开启自动刷新',
      child: TextButton.icon(
        onPressed: () {
          setState(() {
            _isAutoRefresh = !_isAutoRefresh;
            if (_isAutoRefresh) {
              _provider.startAutoRefresh(interval: const Duration(seconds: 5));
            } else {
              _provider.stopAutoRefresh();
            }
          });
        },
        icon: Icon(
          _isAutoRefresh ? Icons.pause : Icons.play_arrow,
          color: _isAutoRefresh ? Colors.green : Colors.grey,
        ),
        label: Text(
          _isAutoRefresh ? '自动刷新' : '已暂停',
          style: TextStyle(
            color: _isAutoRefresh ? Colors.green : Colors.grey,
          ),
        ),
      ),
    );
  }
}
