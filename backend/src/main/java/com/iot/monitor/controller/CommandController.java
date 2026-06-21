package com.iot.monitor.controller;

import com.iot.monitor.dto.CommandRequestDTO;
import com.iot.monitor.dto.CommandResponseDTO;
import com.iot.monitor.service.CommandService;
import javax.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/commands")
public class CommandController {

    private final CommandService commandService;

    public CommandController(CommandService commandService) {
        this.commandService = commandService;
    }

    @PostMapping("/self-check")
    public ResponseEntity<CommandResponseDTO> sendSelfCheckCommand(
            @Valid @RequestBody CommandRequestDTO requestDTO) {

        CommandResponseDTO response = commandService.sendSelfCheckCommand(requestDTO.getDeviceId());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/send")
    public ResponseEntity<CommandResponseDTO> sendCustomCommand(
            @Valid @RequestBody CommandRequestDTO requestDTO) {

        CommandResponseDTO response = commandService.sendCustomCommand(
                requestDTO.getDeviceId(),
                requestDTO.getCommandType()
        );
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{deviceId}/self-check")
    public ResponseEntity<CommandResponseDTO> sendSelfCheckByGet(
            @PathVariable String deviceId) {

        CommandResponseDTO response = commandService.sendSelfCheckCommand(deviceId);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/history")
    public ResponseEntity<Map<String, CommandResponseDTO>> getCommandHistory() {
        return ResponseEntity.ok(commandService.getCommandHistory());
    }
}
