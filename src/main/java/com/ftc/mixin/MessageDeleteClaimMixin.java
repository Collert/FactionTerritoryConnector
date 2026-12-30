package com.ftc.mixin;

import com.ftc.ClaimService;
import com.talhanation.recruits.network.MessageDeleteClaim;
import com.talhanation.recruits.world.RecruitsClaim;
import net.minecraftforge.network.NetworkEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Recruits lets any player's game change any claim. Check who's asking first. */
@Mixin(value = MessageDeleteClaim.class, remap = false)
public class MessageDeleteClaimMixin {
    @Shadow
    private java.util.UUID claimId;

    @Inject(method = "executeServerSide", at = @At("HEAD"), cancellable = true)
    private void ftc$check(NetworkEvent.Context context, CallbackInfo ci) {
        ci.cancel();
        if (context.getSender() == null || claimId == null) return;
        RecruitsClaim known = com.talhanation.recruits.ClaimEvents.recruitsClaimManager.getClaim(claimId);
        if (known == null) return;
        RecruitsClaim edited = RecruitsClaim.fromNBT(known.toNBT());
        edited.isRemoved = true;
        ClaimService.handleRecruitsEdit(context.getSender(), edited);
    }
}
