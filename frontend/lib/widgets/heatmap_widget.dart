import 'package:flutter/material.dart';
import '../models/device.dart';
import 'package:intl/intl.dart';

class HeatmapWidget extends StatelessWidget {
  final List<HeatmapData> heatmapData;

  const HeatmapWidget({super.key, required this.heatmapData});

  Color getLoadColor(double loadScore) {
    if (loadScore < 30) {
      return Colors.green;
    } else if (loadScore < 50) {
      return Colors.lightGreen;
    } else if (loadScore < 70) {
      return Colors.yellow;
    } else if (loadScore < 85) {
      return Colors.orange;
    } else {
      return Colors.red;
    }
  }

  Color getTextColor(double loadScore) {
    if (loadScore < 50) {
      return Colors.black87;
    } else {
      return Colors.white;
    }
  }

  String getLoadStatus(double loadScore) {
    if (loadScore < 30) {
      return '低负载';
    } else if (loadScore < 50) {
      return '正常';
    } else if (loadScore < 70) {
      return '中负载';
    } else if (loadScore < 85) {
      return '高负载';
    } else {
      return '过载';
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
                const Icon(Icons.thermostat, color: Colors.blue),
                const SizedBox(width: 8),
                Text(
                  '机房实时热力图',
                  style: Theme.of(context).textTheme.titleLarge?.copyWith(
                        fontWeight: FontWeight.bold,
                      ),
                ),
              ],
            ),
            const SizedBox(height: 16),
            GridView.builder(
              shrinkWrap: true,
              physics: const NeverScrollableScrollPhysics(),
              gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
                crossAxisCount: 2,
                crossAxisSpacing: 16,
                mainAxisSpacing: 16,
                childAspectRatio: 1.3,
              ),
              itemCount: heatmapData.length,
              itemBuilder: (context, index) {
                final data = heatmapData[index];
                final bgColor = getLoadColor(data.loadScore);
                final textColor = getTextColor(data.loadScore);

                return Container(
                  decoration: BoxDecoration(
                    gradient: LinearGradient(
                      begin: Alignment.topLeft,
                      end: Alignment.bottomRight,
                      colors: [
                        bgColor.withOpacity(0.8),
                        bgColor,
                      ],
                    ),
                    borderRadius: BorderRadius.circular(12),
                    boxShadow: [
                      BoxShadow(
                        color: bgColor.withOpacity(0.3),
                        blurRadius: 8,
                        offset: const Offset(0, 4),
                      ),
                    ],
                  ),
                  child: Padding(
                    padding: const EdgeInsets.all(16.0),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      mainAxisAlignment: MainAxisAlignment.spaceBetween,
                      children: [
                        Row(
                          mainAxisAlignment: MainAxisAlignment.spaceBetween,
                          children: [
                            Text(
                              data.zone.displayName,
                              style: Theme.of(context)
                                  .textTheme
                                  .titleMedium
                                  ?.copyWith(
                                    color: textColor,
                                    fontWeight: FontWeight.bold,
                                  ),
                            ),
                            Container(
                              padding: const EdgeInsets.symmetric(
                                horizontal: 8,
                                vertical: 4,
                              ),
                              decoration: BoxDecoration(
                                color: textColor.withOpacity(0.2),
                                borderRadius: BorderRadius.circular(12),
                              ),
                              child: Text(
                                getLoadStatus(data.loadScore),
                                style: TextStyle(
                                  color: textColor,
                                  fontSize: 12,
                                  fontWeight: FontWeight.w500,
                                ),
                              ),
                            ),
                          ],
                        ),
                        const SizedBox(height: 8),
                        Expanded(
                          child: Center(
                            child: Column(
                              mainAxisAlignment: MainAxisAlignment.center,
                              children: [
                                Text(
                                  '${data.loadScore.toStringAsFixed(1)}%',
                                  style: Theme.of(context)
                                      .textTheme
                                      .displaySmall
                                      ?.copyWith(
                                        color: textColor,
                                        fontWeight: FontWeight.bold,
                                      ),
                                ),
                                Text(
                                  '负载指数',
                                  style: TextStyle(
                                    color: textColor.withOpacity(0.8),
                                    fontSize: 14,
                                  ),
                                ),
                              ],
                            ),
                          ),
                        ),
                        Row(
                          mainAxisAlignment: MainAxisAlignment.spaceBetween,
                          children: [
                            _buildStatItem(
                              icon: Icons.thermostat,
                              label: 'CPU温度',
                              value: '${data.avgCpuTemp.toStringAsFixed(1)}°C',
                              textColor: textColor,
                            ),
                            _buildStatItem(
                              icon: Icons.memory,
                              label: '内存占用',
                              value: '${data.avgMemoryUsage.toStringAsFixed(1)}%',
                              textColor: textColor,
                            ),
                          ],
                        ),
                        const SizedBox(height: 8),
                        Row(
                          mainAxisAlignment: MainAxisAlignment.spaceBetween,
                          children: [
                            _buildDeviceCount(
                              '设备总数',
                              data.deviceCount,
                              textColor,
                            ),
                            _buildDeviceCount(
                              '在线设备',
                              data.onlineCount,
                              textColor,
                              isOnline: true,
                            ),
                          ],
                        ),
                      ],
                    ),
                  ),
                );
              },
            ),
            const SizedBox(height: 16),
            _buildLegend(),
          ],
        ),
      ),
    );
  }

  Widget _buildStatItem({
    required IconData icon,
    required String label,
    required String value,
    required Color textColor,
  }) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Row(
          children: [
            Icon(icon, size: 16, color: textColor),
            const SizedBox(width: 4),
            Text(
              value,
              style: TextStyle(
                color: textColor,
                fontWeight: FontWeight.bold,
                fontSize: 14,
              ),
            ),
          ],
        ),
        Text(
          label,
          style: TextStyle(
            color: textColor.withOpacity(0.7),
            fontSize: 12,
          ),
        ),
      ],
    );
  }

  Widget _buildDeviceCount(String label, int count, Color textColor,
      {bool isOnline = false}) {
    return Row(
      children: [
        Container(
          width: 8,
          height: 8,
          decoration: BoxDecoration(
            color: isOnline ? Colors.greenAccent : textColor.withOpacity(0.5),
            shape: BoxShape.circle,
          ),
        ),
        const SizedBox(width: 4),
        Text(
          '$label: $count',
          style: TextStyle(
            color: textColor,
            fontSize: 12,
          ),
        ),
      ],
    );
  }

  Widget _buildLegend() {
    return Container(
      padding: const EdgeInsets.all(12),
      decoration: BoxDecoration(
        color: Colors.grey[100],
        borderRadius: BorderRadius.circular(8),
      ),
      child: Row(
        mainAxisAlignment: MainAxisAlignment.spaceEvenly,
        children: [
          _buildLegendItem(Colors.green, '0-30%', '低负载'),
          _buildLegendItem(Colors.lightGreen, '30-50%', '正常'),
          _buildLegendItem(Colors.yellow, '50-70%', '中负载'),
          _buildLegendItem(Colors.orange, '70-85%', '高负载'),
          _buildLegendItem(Colors.red, '85-100%', '过载'),
        ],
      ),
    );
  }

  Widget _buildLegendItem(Color color, String range, String label) {
    return Row(
      children: [
        Container(
          width: 16,
          height: 16,
          decoration: BoxDecoration(
            color: color,
            borderRadius: BorderRadius.circular(4),
          ),
        ),
        const SizedBox(width: 4),
        Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(
              range,
              style: const TextStyle(
                fontSize: 11,
                fontWeight: FontWeight.bold,
              ),
            ),
            Text(
              label,
              style: const TextStyle(
                fontSize: 10,
                color: Colors.grey,
              ),
            ),
          ],
        ),
      ],
    );
  }
}
