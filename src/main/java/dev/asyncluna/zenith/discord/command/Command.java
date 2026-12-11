package dev.asyncluna.zenith.discord.command;

import discord4j.rest.util.Permission;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.stereotype.Component;

@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Component
public @interface Command {
    String name();

    String description();

    /** Polish description shown to users with a Polish Discord client; empty means English-only. */
    String descriptionPl() default "";

    boolean ephemeral() default false;

    Permission[] defaultMemberPermissions() default {};

    boolean dmPermission() default false;
}
