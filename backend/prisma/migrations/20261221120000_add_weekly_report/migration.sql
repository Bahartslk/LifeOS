-- AlterTable
ALTER TABLE "tasks" ADD COLUMN     "completed_at" TIMESTAMPTZ;

-- CreateTable
CREATE TABLE "ai_weekly_comment_usage" (
    "id" UUID NOT NULL,
    "user_id" UUID NOT NULL,
    "usage_date" DATE NOT NULL,
    "comment_count" INTEGER NOT NULL DEFAULT 0,
    "created_at" TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updated_at" TIMESTAMPTZ NOT NULL,

    CONSTRAINT "ai_weekly_comment_usage_pkey" PRIMARY KEY ("id")
);

-- CreateIndex
CREATE UNIQUE INDEX "ai_weekly_comment_usage_user_id_usage_date_key" ON "ai_weekly_comment_usage"("user_id", "usage_date");

-- AddForeignKey
ALTER TABLE "ai_weekly_comment_usage" ADD CONSTRAINT "ai_weekly_comment_usage_user_id_fkey" FOREIGN KEY ("user_id") REFERENCES "users"("id") ON DELETE CASCADE ON UPDATE CASCADE;
