import 'package:flutter/material.dart';
import '../models/device.dart';
import 'package:intl/intl.dart';

class CommandResultDialog extends StatelessWidget {
  final String deviceId;
  final CommandResponse result;

  const CommandResultDialog({
    super.key,
    required this.deviceId,
    required this.result,
  });

  @override
  Widget build(BuildContext context) {
    return AlertDialog(
      title: Row(
      children: [
        Icon(
          result.success ? Icons.check_circle : Icons.error,
          color: result.success ? Colors.green : Colors.red,
        ),
        const SizedBox(width: 8),
        Text('设备自检结果 - $deviceId'),
      ],
    ),
    content: SingleChildScrollView(
      child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          _buildInfoRow(
            '命令类型',
            result.commandType,
            Icons.info,
          ),
          const SizedBox(height: 12),
          _buildInfoRow(
            '执行状态',
            result.success ? '成功' : '失败',
            result.success ? Icons.check : Icons.close,
            valueColor: result.success ? Colors.green : Colors.red,
          ),
          const SizedBox(height: 12),
          _buildInfoRow(
            '执行耗时',
            '${result.executionTimeMs} ms',
            Icons.timer,
          ),
          const SizedBox(height: 12),
          _buildInfoRow(
            '执行时间',
            DateFormat('yyyy-MM-dd HH:mm:ss').format(result.timestamp.toLocal()),
            Icons.access_time,
          ),
          const SizedBox(height: 16),
          const Divider(),
          const SizedBox(height: 8),
          const Text(
            '检测详情:',
            style: TextStyle(
              fontWeight: FontWeight.bold,
              fontSize: 14,
            ),
          ),
          const SizedBox(height: 8),
          Container(
            width: double.infinity,
            padding: const EdgeInsets.all(12),
            decoration: BoxDecoration(
              color: Colors.grey[100],
              borderRadius: BorderRadius.circular(8),
            ),
            child: Text(
              result.result,
              style: TextStyle(
                fontFamily: 'monospace',
                fontSize: 13,
                height: 1.5,
                color: Colors.grey[800],
              ),
            ),
          ),
        ],
      ),
    ),
    actions: [
      TextButton(
        onPressed: () => Navigator.of(context).pop(),
        child: const Text('关闭'),
      ),
      ElevatedButton(
        onPressed: () {
          Navigator.of(context).pop();
        },
        style: ElevatedButton.styleFrom(
          backgroundColor: Colors.blue,
          foregroundColor: Colors.white,
        ),
        child: const Text('确定'),
      ),
    ],
  );
  }

  Widget _buildInfoRow(String label, String value, IconData icon,
      {Color? valueColor}) {
    return Row(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Icon(icon, size: 18, color: Colors.grey[600]),
        const SizedBox(width: 8),
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                label,
                style: TextStyle(
                  color: Colors.grey[600],
                  fontSize: 12,
                ),
              ),
              const SizedBox(height: 2),
              Text(
                value,
                style: TextStyle(
                  fontWeight: FontWeight.bold,
                  color: valueColor,
                  fontSize: 14,
                ),
              ),
            ],
          ),
        ),
      ],
    );
  }
}
