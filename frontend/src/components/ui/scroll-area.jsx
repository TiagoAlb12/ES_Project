import * as React from "react";
import { cn } from "../../lib/utils";

export function ScrollArea({ className, children, ...props }) {
  return (
    <div
      className={cn(
        "relative overflow-y-auto overflow-x-hidden rounded-md border",
        className
      )}
      {...props}
    >
      {children}
    </div>
  );
}
