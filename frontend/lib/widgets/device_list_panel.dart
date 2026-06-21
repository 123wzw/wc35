import 'package:flutter/material.dart';
import '../models/device.dart';
import 'device_card.dart';
import '../services/device_provider.dart';
import 'package:provider/provider.dart';
import 'command_result_dialog.dart';

class DeviceListPanel extends StatefulWidget {
  final Map<RoomZone, List<Device>> groupedDevices;

  const DeviceListPanel({super.key, required this.groupedDevices});

  @override
  State<DeviceListPanel> createState() => _DeviceListPanelState();
}

class _DeviceListPanelState extends State<DeviceListPanel>
    with SingleTickerProviderStateMixin {
  late TabController _tabController;
  RoomZone _selectedZone = RoomZone.ZONE_A;
  String _searchQuery = '';
  bool? _filterOnline;
  final Set<String> _checkingDevices = <String>{};

  @override
  void initState() {
    super.initState();
    _tabController = TabController(length: RoomZone.values.length, vsync: this);
    _tabController.addListener(() {
      setState(() {
        _selectedZone = RoomZone.values[_tabController.index];
      });
    });
  }

  @override
  void dispose() {
    _tabController.dispose();
    super.dispose();
  }

  List<Device> get filteredDevices {
    final devices = widget.groupedDevices[_selectedZone] ?? [];
    return devices.where((device) {
      final matchesSearch = device.deviceId.toLowerCase().contains(
            _searchQuery.toLowerCase(),
          );
      final matchesOnline =
          _filterOnline == null || device.online == _filterOnline;
      return matchesSearch && matchesOnline;
    }).toList();
  }

  Future<void> _handleSelfCheck(String deviceId) async {
    setState(() {
      _checkingDevices.add(deviceId);
    });

    try {
      final provider = Provider.of<DeviceProvider>(context, listen: false);
      final result = await provider.sendSelfCheckCommand(deviceId);

      if (mounted) {
        showDialog(
          context: context,
          builder: (context) => CommandResultDialog(
            deviceId: deviceId,
            result: result,
          ),
        );
      }
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text('自检失败: $e'),
            backgroundColor: Colors.red,
          ),
        );
      }
    } finally {
      if (mounted) {
        setState(() {
          _checkingDevices.remove(deviceId);
        });
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    return Card(
      elevation: 4,
      child: Padding(
        padding: const EdgeInsets.all(16.0),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                const Icon(Icons.devices, color: Colors.blue),
                const SizedBox(width: 8),
                Text(
                  '设备状态面板',
                  style: Theme.of(context).textTheme.titleLarge?.copyWith(
                        fontWeight: FontWeight.bold,
                      ),
                ),
                const Spacer(),
                _buildSummaryStats(),
              ],
            ),
            const SizedBox(height: 16),
            Container(
              decoration: BoxDecoration(
                color: Colors.grey[100],
                borderRadius: BorderRadius.circular(8),
              ),
              child: TabBar(
                controller: _tabController,
                indicator: BoxDecoration(
                  borderRadius: BorderRadius.circular(8),
                  color: Colors.blue,
                ),
                labelColor: Colors.white,
                unselectedLabelColor: Colors.grey[600],
                tabs: RoomZone.values.map((zone) {
                  final devices = widget.groupedDevices[zone] ?? [];
                  final onlineCount =
                      devices.where((d) => d.online).length;
                  return Tab(
                    child: Row(
                      mainAxisAlignment: MainAxisAlignment.center,
                      children: [
                        Text(zone.displayName),
                        const SizedBox(width: 8),
                        Container(
                          padding: const EdgeInsets.symmetric(
                            horizontal: 6,
                            vertical: 2,
                          ),
                          decoration: BoxDecoration(
                            color: Colors.white.withOpacity(0.3),
                            borderRadius: BorderRadius.circular(10),
                          ),
                          child: Text(
                            '$onlineCount/${devices.length}',
                            style: const TextStyle(fontSize: 11),
                          ),
                        ),
                      ],
                    ),
                  );
                }).toList(),
              ),
            ),
            const SizedBox(height: 16),
            _buildFilters(),
            const SizedBox(height: 16),
            _buildDeviceGrid(),
          ],
        ),
      ),
    );
  }

  Widget _buildSummaryStats() {
    final devices = widget.groupedDevices.values.expand((d) => d).toList();
    final total = devices.length;
    final online = devices.where((d) => d.online).length;
    final offline = total - online;

    return Row(
      children: [
        _buildStatChip('总数', total, Colors.blue),
        const SizedBox(width: 8),
        _buildStatChip('在线', online, Colors.green),
        const SizedBox(width: 8),
        _buildStatChip('离线', offline, Colors.grey),
      ],
    );
  }

  Widget _buildStatChip(String label, int count, Color color) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 6),
      decoration: BoxDecoration(
        color: color.withOpacity(0.1),
        borderRadius: BorderRadius.circular(20),
        border: Border.all(color: color.withOpacity(0.3)),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Text(
            '$count',
            style: TextStyle(
              color: color,
              fontWeight: FontWeight.bold,
            ),
          ),
          const SizedBox(width: 4),
          Text(
            label,
            style: TextStyle(
              color: Colors.grey[600],
              fontSize: 12,
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildFilters() {
    return Row(
      children: [
        Expanded(
          child: TextField(
            decoration: InputDecoration(
              hintText: '搜索设备ID...',
              prefixIcon: const Icon(Icons.search),
              border: OutlineInputBorder(
                borderRadius: BorderRadius.circular(8),
              ),
              contentPadding: const EdgeInsets.symmetric(
                horizontal: 12,
                vertical: 8,
              ),
            ),
            onChanged: (value) {
              setState(() {
                _searchQuery = value;
              });
            },
          ),
        ),
        const SizedBox(width: 16),
        DropdownButton<bool?>(
          value: _filterOnline,
          hint: const Text('全部状态'),
          items: [
            const DropdownMenuItem(value: null, child: Text('全部状态')),
            const DropdownMenuItem(value: true, child: Text('在线')),
            const DropdownMenuItem(value: false, child: Text('离线')),
          ],
          onChanged: (value) {
            setState(() {
              _filterOnline = value;
            });
          },
        ),
      ],
    );
  }

  Widget _buildDeviceGrid() {
    final devices = filteredDevices;

    if (devices.isEmpty) {
      return Center(
        child: Padding(
          padding: const EdgeInsets.all(32.0),
          child: Column(
            children: [
              Icon(
                Icons.devices_off,
                size: 48,
                color: Colors.grey[400],
              ),
              const SizedBox(height: 16),
              Text(
                '没有找到设备',
                style: TextStyle(
                  color: Colors.grey[600],
                  fontSize: 16,
                ),
              ),
            ],
          ),
        ),
      );
    }

    return GridView.builder(
      shrinkWrap: true,
      physics: const NeverScrollableScrollPhysics(),
      gridDelegate: const SliverGridDelegateWithMaxCrossAxisExtent(
        maxCrossAxisExtent: 280,
        crossAxisSpacing: 12,
        mainAxisSpacing: 12,
        childAspectRatio: 1.2,
      ),
      itemCount: devices.length,
      itemBuilder: (context, index) {
        final device = devices[index];
        return DeviceCard(
          device: device,
          onSelfCheck: () => _handleSelfCheck(device.deviceId),
          isChecking: _checkingDevices.contains(device.deviceId),
        );
      },
    );
  }
}
