package com.realisticrightclick.mixin;

import com.realisticrightclick.RealisticRightClickClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.item.BlockItem;
import net.minecraft.network.packet.c2s.play.PlayerInputC2SPacket;
import net.minecraft.util.ActionResult;
import net.minecraft.util.ActionResult.Success;
import net.minecraft.util.ActionResult.SwingSource;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
    @Shadow
    public ClientPlayerEntity player;

    @Shadow
    public ClientWorld world;

    @Shadow
    public ClientPlayerInteractionManager interactionManager;

    @Shadow
    public HitResult crosshairTarget;

    @Shadow
    public GameRenderer gameRenderer;

    @Shadow
    private int itemUseCooldown;

    @Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
    private void realisticrightclick$doItemUse(CallbackInfo ci) {
        ci.cancel();

        if (this.player == null || this.world == null || this.interactionManager == null) {
            return;
        }

        if (this.interactionManager.isBreakingBlock()) {
            return;
        }

        this.itemUseCooldown = 4;

        if (this.player.isRiding()) {
            return;
        }

        if (this.realisticrightclick$isOffhandModifierPressed()) {
            this.realisticrightclick$useOffHandAltWithoutEntityOrGuiInteraction();
            return;
        }

        this.realisticrightclick$useMainHandVanillaWithoutFallback();
    }

    private boolean realisticrightclick$isOffhandModifierPressed() {
        return RealisticRightClickClient.OFFHAND_MODIFIER_KEY.isPressed();
    }

    private void realisticrightclick$useMainHandVanillaWithoutFallback() {
        Hand hand = Hand.MAIN_HAND;
        if (!this.player.getStackInHand(hand).isItemEnabled(this.world.getEnabledFeatures())) {
            return;
        }

        if (this.crosshairTarget != null && this.crosshairTarget.getType() == HitResult.Type.ENTITY) {
            EntityHitResult entityHitResult = (EntityHitResult) this.crosshairTarget;
            Entity entity = entityHitResult.getEntity();

            if (!this.world.getWorldBorder().contains(entity.getBlockPos()) || !this.player.canInteractWithEntity(entity, 0.0)) {
                this.realisticrightclick$useItemOnly(hand);
                return;
            }

            ActionResult result = this.interactionManager.interactEntityAtLocation(this.player, entity, entityHitResult, hand);
            if (!result.isAccepted()) {
                result = this.interactionManager.interactEntity(this.player, entity, hand);
            }

            if (result instanceof Success success) {
                if (success.swingSource() == SwingSource.CLIENT) {
                    this.player.swingHand(hand);
                }
                return;
            }
        } else if (this.crosshairTarget != null && this.crosshairTarget.getType() == HitResult.Type.BLOCK) {
            BlockHitResult blockHitResult = (BlockHitResult) this.crosshairTarget;
            int stackCount = this.player.getStackInHand(hand).getCount();
            ActionResult result = this.realisticrightclick$interactMainHandBlockWithoutOffHandSneakInfluence(blockHitResult);

            if (result instanceof Success success) {
                if (success.swingSource() == SwingSource.CLIENT) {
                    this.player.swingHand(hand);
                }
                if (!this.player.getStackInHand(hand).isEmpty()
                        && (this.player.getStackInHand(hand).getCount() != stackCount || this.player.isInCreativeMode())) {
                    this.gameRenderer.firstPersonRenderer.resetEquipProgress(hand);
                }
                return;
            }

            if (result instanceof ActionResult.Fail) {
                return;
            }
        }

        this.realisticrightclick$useItemOnly(hand);
    }

    private ActionResult realisticrightclick$interactMainHandBlockWithoutOffHandSneakInfluence(BlockHitResult blockHitResult) {
        if (this.player.isSneaking()
                && !this.player.getMainHandStack().isEmpty()
                && !this.player.getOffHandStack().isEmpty()) {
            ActionResult itemResult = this.interactionManager.interactItem(this.player, Hand.MAIN_HAND);

            if (itemResult instanceof Success success) {
                if (success.swingSource() == SwingSource.CLIENT) {
                    this.player.swingHand(Hand.MAIN_HAND);
                }
                this.gameRenderer.firstPersonRenderer.resetEquipProgress(Hand.MAIN_HAND);
                return ActionResult.FAIL;
            }

            if (itemResult instanceof ActionResult.Fail) {
                return ActionResult.FAIL;
            }

            if (this.player.getMainHandStack().getItem() instanceof BlockItem) {
                return this.interactionManager.interactBlock(this.player, Hand.MAIN_HAND, blockHitResult);
            }

            return this.realisticrightclick$interactMainHandBlockTemporarilyUnsneaking(blockHitResult);
        }

        if (this.player.isSneaking()
                && this.player.getMainHandStack().isEmpty()
                && !this.player.getOffHandStack().isEmpty()) {
            return this.realisticrightclick$interactMainHandBlockTemporarilyUnsneaking(blockHitResult);
        }

        return this.interactionManager.interactBlock(this.player, Hand.MAIN_HAND, blockHitResult);
    }

    private ActionResult realisticrightclick$interactMainHandBlockTemporarilyUnsneaking(BlockHitResult blockHitResult) {
        PlayerInput currentInput = this.player.input.playerInput;
        PlayerInput unsneakInput = new PlayerInput(
                currentInput.forward(),
                currentInput.backward(),
                currentInput.left(),
                currentInput.right(),
                currentInput.jump(),
                false,
                currentInput.sprint()
        );

        this.player.networkHandler.sendPacket(new PlayerInputC2SPacket(unsneakInput));
        ActionResult result = this.interactionManager.interactBlock(this.player, Hand.MAIN_HAND, blockHitResult);
        this.player.networkHandler.sendPacket(new PlayerInputC2SPacket(currentInput));
        return result;
    }

    private void realisticrightclick$useOffHandAltWithoutEntityOrGuiInteraction() {
        Hand hand = Hand.OFF_HAND;
        if (!this.player.getStackInHand(hand).isItemEnabled(this.world.getEnabledFeatures())) {
            return;
        }

        if (this.crosshairTarget == null) {
            this.realisticrightclick$useItemOnly(hand);
            return;
        }

        if (this.crosshairTarget.getType() == HitResult.Type.ENTITY) {
            this.realisticrightclick$useItemOnly(hand);
            return;
        }

        if (this.crosshairTarget.getType() == HitResult.Type.BLOCK) {
            BlockHitResult blockHitResult = (BlockHitResult) this.crosshairTarget;

            if (this.realisticrightclick$isGuiBlock(blockHitResult)) {
                this.realisticrightclick$useItemOnly(hand);
                return;
            }

            int stackCount = this.player.getStackInHand(hand).getCount();
            ActionResult result = this.interactionManager.interactBlock(this.player, hand, blockHitResult);

            if (result instanceof Success success) {
                if (success.swingSource() == SwingSource.CLIENT) {
                    this.player.swingHand(hand);
                }
                if (!this.player.getStackInHand(hand).isEmpty()
                        && (this.player.getStackInHand(hand).getCount() != stackCount || this.player.isInCreativeMode())) {
                    this.gameRenderer.firstPersonRenderer.resetEquipProgress(hand);
                }
                return;
            }

            if (result instanceof ActionResult.Fail) {
                return;
            }

            this.realisticrightclick$useItemOnly(hand);
            return;
        }

        this.realisticrightclick$useItemOnly(hand);
    }

    private boolean realisticrightclick$isGuiBlock(BlockHitResult blockHitResult) {
        return this.world.getBlockState(blockHitResult.getBlockPos())
                .createScreenHandlerFactory(this.world, blockHitResult.getBlockPos()) != null;
    }

    private void realisticrightclick$useItemOnly(Hand hand) {
        if (!this.player.getStackInHand(hand).isItemEnabled(this.world.getEnabledFeatures())) {
            return;
        }
        if (this.player.getStackInHand(hand).isEmpty()) {
            return;
        }

        ActionResult result = this.interactionManager.interactItem(this.player, hand);

        if (result instanceof Success success) {
            if (success.swingSource() == SwingSource.CLIENT) {
                this.player.swingHand(hand);
            }
            this.gameRenderer.firstPersonRenderer.resetEquipProgress(hand);
        }
    }
}
