-- CreateEnum
CREATE TYPE "DayPeriod" AS ENUM ('MORNING', 'AFTERNOON', 'EVENING');

-- AlterTable
ALTER TABLE "trips" ADD COLUMN     "ai_plan" JSONB;

-- AlterTable
ALTER TABLE "itinerary_items" ADD COLUMN     "day_period" "DayPeriod";

-- CreateTable
CREATE TABLE "ai_trip_plan_usage" (
    "id" UUID NOT NULL,
    "user_id" UUID NOT NULL,
    "usage_date" DATE NOT NULL,
    "plan_count" INTEGER NOT NULL DEFAULT 0,
    "created_at" TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updated_at" TIMESTAMPTZ NOT NULL,

    CONSTRAINT "ai_trip_plan_usage_pkey" PRIMARY KEY ("id")
);

-- CreateIndex
CREATE UNIQUE INDEX "ai_trip_plan_usage_user_id_usage_date_key" ON "ai_trip_plan_usage"("user_id", "usage_date");

-- AddForeignKey
ALTER TABLE "ai_trip_plan_usage" ADD CONSTRAINT "ai_trip_plan_usage_user_id_fkey" FOREIGN KEY ("user_id") REFERENCES "users"("id") ON DELETE CASCADE ON UPDATE CASCADE;
