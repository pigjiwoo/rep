package org.examdd.rep.commands;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.examdd.rep.Rep;
import org.examdd.rep.managers.EconomyManager;

public class AddCoinCommand implements CommandExecutor {

    private final Rep plugin;

    public AddCoinCommand(Rep plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // OP 권한 확인
        if (!sender.hasPermission("economy.admin")) {
            sender.sendMessage("§c이 명령어를 사용할 권한이 없습니다!");
            return true;
        }

        // 인자 확인
        if (args.length != 2) {
            sender.sendMessage("§c사용법: /코인추가 <닉네임> <금액>");
            return true;
        }

        String targetName = args[0];
        double amount;

        try {
            amount = Double.parseDouble(args[1]);
        } catch (NumberFormatException e) {
            sender.sendMessage("§c금액은 숫자여야 합니다!");
            return true;
        }

        if (amount <= 0) {
            sender.sendMessage("§c금액은 0보다 커야 합니다!");
            return true;
        }

        // 플레이어 찾기
        Player target = Bukkit.getPlayer(targetName);
        if (target == null) {
            sender.sendMessage("§c해당 플레이어를 찾을 수 없습니다!");
            return true;
        }

        // 코인 추가
        plugin.getEconomyManager().addCoins(target.getUniqueId(), amount);

        sender.sendMessage("§a" + target.getName() + "§7님에게 §e" +
                EconomyManager.formatNumber(amount) + " 코인§7을 지급했습니다!");
        target.sendMessage("§a관리자로부터 §e" +
                EconomyManager.formatNumber(amount) + " 코인§a을 받았습니다!");

        return true;
    }
}