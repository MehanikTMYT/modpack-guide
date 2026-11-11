package com.modpackguide.integration.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.modpackguide.integration.ModpackGuideIntegration;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/**
 * Клавиша «Открыть руководство для предмета под курсором».
 *
 * <p>Конфликт-контекст GUI (срабатывает только при открытом интерфейсе, как хоткей GuideME),
 * категория своя — назначение переназначается в «Управление → Категория Modpack Guide».
 * Клавиша по умолчанию H не используется ни GuideME (G), ни клавишами EMI
 * (R/U/A/Backspace/Shift/Ctrl+O/Ctrl+F), ни ванильным инвентарём.</p>
 *
 * <p>Ловушка vanilla 26: {@code KeyboardHandler} ставит {@code KeyMapping.click()} только при
 * закрытом экране ({@code handlesGameInput = screen == null}), поэтому в интерфейсах один
 * {@code consumeClick()} в тике не срабатывает. В GUI навигация ловится событием
 * {@link ScreenEvent.KeyPressed.Post} — оно уходит только когда экран не поглотил клавишу
 * (ввод в поиске EMI и чате не перехватывается). Дребезг повторных нажатий (key repeat)
 * отсекается паузой 400 мс.</p>
 */
@EventBusSubscriber(modid = ModpackGuideIntegration.MODID, value = Dist.CLIENT)
public final class ClientKeybinds {

    public static final String KEY_ID = "key.modpack_guide.open_guide";
    private static final long REPEAT_DEBOUNCE_MS = 400L;

    private static KeyMapping openGuide;
    private static long lastTriggerAt;

    private ClientKeybinds() {}

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        // NeoForge-путь без deprecated Category.register: категория регистрируется событием.
        KeyMapping.Category category =
                new KeyMapping.Category(Identifier.fromNamespaceAndPath("modpack_guide", "controls"));
        event.registerCategory(category);
        openGuide = new KeyMapping(KEY_ID, KeyConflictContext.GUI, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, category);
        event.register(openGuide);
    }

    /** Игра без экрана: штатная очередь кликов клавиш. */
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        if (openGuide == null) {
            return;
        }
        while (openGuide.consumeClick()) {
            trigger();
        }
    }

    /** Экран открыт: GUI-клавиши в очередь не ставятся — реагируем на событие нажатия. */
    @SubscribeEvent
    public static void onScreenKeyPressed(ScreenEvent.KeyPressed.Post event) {
        if (openGuide == null) {
            return;
        }
        if (event.getScreen() instanceof KeyBindsScreen) {
            return; // не срабатываем во время переназначения клавиш
        }
        long now = System.currentTimeMillis();
        if (now - lastTriggerAt < REPEAT_DEBOUNCE_MS) {
            return; // key repeat при удержании
        }
        InputConstants.Key pressed = InputConstants.getKey(event.getKeyEvent());
        if (openGuide.isActiveAndMatches(pressed)) {
            trigger();
        }
    }

    private static void trigger() {
        lastTriggerAt = System.currentTimeMillis();
        if (ModList.get().isLoaded("emi")) {
            EmiGuideActions.openForHoveredStack();
        } else {
            Player player = Minecraft.getInstance().player;
            if (player != null) {
                player.sendSystemMessage(Component.translatable("modpack_guide.no_emi"));
            }
        }
    }
}
