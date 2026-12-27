package l2r.gameserver.custom;

import l2r.Config;
import l2r.gameserver.data.xml.impl.ClassListData;
import l2r.gameserver.model.actor.instance.L2PcInstance;
import l2r.gameserver.model.base.ClassId;
import l2r.gameserver.network.serverpackets.NpcHtmlMessage;
import l2r.util.PropertiesParser;

public final class ClassUpgrade {
	public static final String BYPASS = "war_change_class";

	private static final boolean ENABLED = new PropertiesParser(Config.CHARACTER_CONFIG_FILE)
			.getBoolean("ClassUpgradeWindow", true);

	private ClassUpgrade() {
	}

	/** Nível exigido conforme a classe atual (base, 1ª ou 2ª). */
	private static int minLevel(ClassId classId) {
		return switch (classId.level()) {
		case 0 -> 20;
		case 1 -> 40;
		case 2 -> 76;
		default -> Integer.MAX_VALUE;
		};
	}

	private static boolean isValidTarget(ClassId current, ClassId target) {
		if ((target.level() != 3) || (target.getRace() == null)) {
			return false;
		}
		// Judicator vem do Inspector, que não descende do Male Soldier
		return target.childOf(current) || ((current == ClassId.maleSoldier) && (target == ClassId.judicator));
	}

	private static boolean canUpgrade(L2PcInstance player) {
		return ENABLED && (player.getLevel() >= minLevel(player.getClassId())) && !player.isInOlympiadMode();
	}

	public static void showWindow(L2PcInstance player) {
		if (!canUpgrade(player)) {
			return;
		}

		final StringBuilder buttons = new StringBuilder();
		for (ClassId classId : ClassId.values()) {
			if (isValidTarget(player.getClassId(), classId)) {
				buttons.append("<button action=\"bypass -h ").append(BYPASS).append(' ').append(classId.getId());
				buttons.append("\" value=\"").append(ClassListData.getInstance().getClass(classId).getClassName());
				buttons.append(
						"\" width=200 height=23 back=\"L2UI_CT1.Button_DF_Down\" fore=\"L2UI_CT1.Button_DF\"><br>");
			}
		}

		if (buttons.isEmpty()) {
			return;
		}

		player.sendPacket(new NpcHtmlMessage(0,
				"<html><title>Class Manager</title><body><center><br><br>Choose your <font color=LEVEL>Class</font><br1><font color=FF0000>Warning:</font> Can't be changed!<br><br>"
						+ buttons + "</center></body></html>"));
	}

	public static void changeClass(L2PcInstance player, String command) {
		if (!canUpgrade(player) || player.isDead()) {
			return;
		}

		final int id;
		try {
			id = Integer.parseInt(command.substring(BYPASS.length()).trim());
		} catch (NumberFormatException e) {
			return;
		}

		final ClassId target = ClassId.getClassId(id);
		if ((target == null) || !isValidTarget(player.getClassId(), target)) {
			return;
		}

		player.setClassId(id);
		if (!player.isSubClassActive()) {
			player.setBaseClass(player.getActiveClass());
		}
		player.broadcastUserInfo();
	}
	
	/** Converte uma 2ª classe na 3ª correspondente (usado na criação de subclasse). */
	public static int finalClass(int classId)
	{
		final ClassId current = ClassId.getClassId(classId);
		for (ClassId target : ClassId.values())
		{
			if ((target.level() == 3) && target.childOf(current))
			{
				return target.getId();
			}
		}
		return classId;
	}
}
